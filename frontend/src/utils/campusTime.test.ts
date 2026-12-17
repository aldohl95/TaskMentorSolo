import test from 'node:test';
import assert from 'node:assert/strict';
import process from 'node:process';
import { campusDate, campusTimeRange, groupByCampusDate } from './campusTime.ts';

test('shows the campus clock time whatever timezone the browser is in', () => {
  const original = process.env.TZ;
  try {
    for (const zone of ['America/Los_Angeles', 'America/New_York', 'Asia/Tokyo']) {
      process.env.TZ = zone;
      assert.equal(campusDate('2027-01-12T14:00:00-08:00'), 'Tuesday, Jan 12, 2027');
      assert.equal(
        campusTimeRange({ startsAt: '2027-01-12T14:00:00-08:00', endsAt: '2027-01-12T14:30:00-08:00' }).replace(/\s/g, ' '),
        '2:00 PM to 2:30 PM'
      );
    }
  } finally {
    if (original === undefined) delete process.env.TZ;
    else process.env.TZ = original;
  }
});

test('reads times that come without seconds', () => {
  assert.equal(campusDate('2027-01-12T14:00-08:00'), 'Tuesday, Jan 12, 2027');
});

test('groups slots by campus day, keeping their order', () => {
  const slots = ['2027-01-12T17:00:00-08:00', '2027-01-12T17:30:00-08:00', '2027-01-19T17:00:00-08:00']
    .map((startsAt) => ({ startsAt }));
  assert.deepEqual(groupByCampusDate(slots), [[slots[0], slots[1]], [slots[2]]]);
});
