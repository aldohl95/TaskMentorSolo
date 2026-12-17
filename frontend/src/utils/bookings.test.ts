import test from 'node:test';
import assert from 'node:assert/strict';
import { bookingState, canStillCancel, cancelledByText, upcomingFirst } from './bookings.ts';

const NOON = Date.parse('2027-01-12T12:00:00-08:00');

test('cancelling is closed at the deadline itself', () => {
  assert.equal(canStillCancel({ cancelUntil: '2027-01-12T12:00:01-08:00' }, NOON), true);
  assert.equal(canStillCancel({ cancelUntil: '2027-01-12T12:00:00-08:00' }, NOON), false);
  assert.equal(canStillCancel({ cancelUntil: '2027-01-12T11:00:00-08:00' }, NOON), false);
});

test('a booking is past once its session ends, unless it was cancelled', () => {
  const ended = '2027-01-12T12:00:00-08:00';
  const later = '2027-01-12T12:30:00-08:00';
  assert.equal(bookingState({ status: 'BOOKED', endsAt: later }, NOON), 'Booked');
  assert.equal(bookingState({ status: 'BOOKED', endsAt: ended }, NOON), 'Past');
  assert.equal(bookingState({ status: 'CANCELLED', endsAt: ended }, NOON), 'Cancelled');
});

test('lists upcoming bookings soonest first, then past ones most recent first', () => {
  const bookings = ['10', '11', '13', '14'].map((hour) => ({ endsAt: `2027-01-12T${hour}:00:00-08:00` }));
  assert.deepEqual(upcomingFirst(bookings, NOON), [bookings[2], bookings[3], bookings[1], bookings[0]]);
});

test('says who cancelled, from the viewer\'s side', () => {
  const byStudent = { status: 'CANCELLED', cancelledBy: 'STUDENT' } as const;
  const byMentor = { status: 'CANCELLED', cancelledBy: 'MENTOR' } as const;
  assert.equal(cancelledByText(byStudent, 'STUDENT'), 'Cancelled by you');
  assert.equal(cancelledByText(byMentor, 'STUDENT'), 'Cancelled by your mentor');
  assert.equal(cancelledByText(byStudent, 'MENTOR'), 'Cancelled by the student');
  assert.equal(cancelledByText(byMentor, 'MENTOR'), 'Cancelled by you');
  assert.equal(cancelledByText({ status: 'BOOKED' }, 'STUDENT'), null);
});
