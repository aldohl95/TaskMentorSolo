import { useQuery } from '@tanstack/react-query';
import { helpQuery } from '../api/queries.ts';
import { LINK } from '../utils/styles';
import { NOTICE_DATE, NOTICE_VERSION } from '../utils/testerNotice';

const LIST = 'list-disc pl-5 space-y-2';

function TesterNotice() {
  const { data } = useQuery(helpQuery);
  return (
    <div className="space-y-3">
      <p className="text-mauve">Version {NOTICE_VERSION}, {NOTICE_DATE}</p>
      <p>
        TaskMentor is a personal project created by Tevita Mathias. It is not run, sponsored, or endorsed by Skagit Valley College.
        You can reach me at{' '}
        {data
          ? <a href={`mailto:${data.supportEmail}`} className={`${LINK} break-words`}>{data.supportEmail}</a>
          : 'the address on the Help and privacy page'}.
      </p>
      <h3 className="font-bold">What I collect from you</h3>
      <p>
        Your name, college email address and password. The password is stored in a form nobody can read. If you book a session: the time,
        the topic, any message you write, and whether you attended. If you tutor: your background, your classes, when you’re free, and
        the time you log. Major, graduation year, interests and a short bio are optional for students. I also keep any feedback you send me.
      </p>
      <h3 className="font-bold">What the app records by itself</h3>
      <ul className={LIST}>
        <li>When you create your account, agree to this notice, book, cancel or confirm something.</li>
        <li>Failed login attempts, for about a day.</li>
        <li>Copies of the emails it sends you, for about 30 days.</li>
        <li>
          Technical error records, for about 30 days. Reports from your browser list the page, the kind of account and the browser
          version, not your name.
        </li>
      </ul>
      <p>
        The hosting service uses your IP address to deliver the site and block floods of requests. I don’t keep a log of IP addresses. One
        cookie keeps you logged in. There are no analytics, ads or tracking.
      </p>
      <h3 className="font-bold">Why</h3>
      <p>To run the app, contact you about the test, and fix problems. I won’t sell your information or use it for advertising.</p>
      <h3 className="font-bold">Who can see it</h3>
      <ul className={LIST}>
        <li><strong>Me.</strong> I run the app, so I can see everything except your password.</li>
        <li>
          <strong>Tutors you book or check in with.</strong> If you book, they see your name, email, message and any optional profile
          details. If you check in at drop-in hours, they see your name. They also see your attendance and the hours you spent with them.
        </li>
        <li>
          <strong>Other testers.</strong> Anyone logged in can see a tutor’s name, bio, background, classes and open times. Students see a
          tutor’s email after booking. Students can’t see other students.
        </li>
        <li>
          <strong>Services that run the app.</strong> Amazon Web Services provides the hosting, the database and the email sending. Google
          (Gmail) holds messages you send me.
        </li>
      </ul>
      <h3 className="font-bold">Storage and deletion</h3>
      <p>
        Your information is stored in an encrypted database on Amazon Web Services in Oregon, in the United States. Only I can get into
        it. I’ll delete it by April 22, 2027, or sooner if you ask. Backups are deleted within a week after that.
      </p>
      <h3 className="font-bold">Your choices</h3>
      <p>
        Testing is voluntary, and you can stop at any time for any reason. Email me to see, correct, or delete your information. The test
        is for people in the Skagit Valley area.
      </p>
      <h3 className="font-bold">Please note</h3>
      <p>
        This is unfinished test software. It may have bugs or lose data, so please don’t enter sensitive information, such as your college
        ID, grades or health details. If I learn that your information has been exposed, I’ll tell you promptly.
      </p>
    </div>
  );
}

export default TesterNotice;
