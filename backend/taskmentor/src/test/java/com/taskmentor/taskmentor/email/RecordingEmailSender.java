package com.taskmentor.taskmentor.email;

import org.springframework.mail.MailSendException;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class RecordingEmailSender implements EmailSender {

    private final List<Email> sent = new CopyOnWriteArrayList<>();
    private final Map<String, Integer> failuresLeft = new ConcurrentHashMap<>();
    private final Map<String, Integer> attempts = new ConcurrentHashMap<>();
    private final Map<String, Hold> holds = new ConcurrentHashMap<>();

    public static final class Hold {
        private final CountDownLatch held = new CountDownLatch(1);
        private final CountDownLatch released = new CountDownLatch(1);

        public boolean awaitHeld() throws InterruptedException {
            return held.await(10, TimeUnit.SECONDS);
        }

        public void release() {
            released.countDown();
        }

        private void hold() {
            held.countDown();
            try {
                released.await(10, TimeUnit.SECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }

    @Override
    public void send(Email email) {
        attempts.merge(email.to(), 1, Integer::sum);
        Hold hold = holds.remove(email.to());
        if (hold != null) {
            hold.hold();
        }
        if (failuresLeft.getOrDefault(email.to(), 0) > 0) {
            failuresLeft.merge(email.to(), -1, Integer::sum);
            throw new MailSendException("Failed messages: jakarta.mail.SendFailedException: Invalid Addresses;\n"
                    + "  nested exception is: 550 5.1.1 <" + email.to() + ">: Recipient address rejected");
        }
        sent.add(email);
    }

    public List<Email> sentTo(String address) {
        return sent.stream().filter(email -> email.to().equals(address)).toList();
    }

    public Hold holdNextSendTo(String address) {
        Hold hold = new Hold();
        holds.put(address, hold);
        return hold;
    }

    public int attemptsTo(String address) {
        return attempts.getOrDefault(address, 0);
    }

    public void failFor(String address, int times) {
        failuresLeft.put(address, times);
    }
}
