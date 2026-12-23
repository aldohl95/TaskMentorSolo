import assert from 'node:assert/strict';
import { test } from 'node:test';
import { layWeek, mondayOf, publishPlan, shiftDays } from './week.ts';

const session = (slotId: number, startsAt: string, endsAt: string, status = 'OPEN') => ({ slotId, startsAt, endsAt, status });
const at = (id: number, day: string, from: string, to: string, status?: string) =>
  session(id, `${day}T${from}:00-08:00`, `${day}T${to}:00-08:00`, status);

test('a week starts on Monday, also from a Sunday and across a new year', () => {
  assert.equal(mondayOf('2027-01-13'), '2027-01-11');
  assert.equal(mondayOf('2027-01-11'), '2027-01-11');
  assert.equal(mondayOf('2027-01-17'), '2027-01-11');
  assert.equal(mondayOf('2027-01-02'), '2026-12-28');
  assert.equal(shiftDays('2026-12-28', 7), '2027-01-04');
});

test('an ordinary week shows Monday to Friday, 9 to 5, with each session on its day', () => {
  const week = layWeek([at(1, '2027-01-12', '14:00', '14:30'), at(2, '2027-01-20', '10:00', '10:30')], '2027-01-11');
  assert.deepEqual(week.days.map(({ date }) => date), ['2027-01-11', '2027-01-12', '2027-01-13', '2027-01-14', '2027-01-15']);
  assert.deepEqual([week.fromHour, week.toHour], [9, 17]);
  assert.deepEqual(week.days.map(({ sessions }) => sessions.map(({ session: { slotId }, start, minutes }) => [slotId, start, minutes])),
    [[], [[1, 14 * 60, 30]], [], [], []]);
});

test('a weekend session brings the weekend into view', () => {
  const week = layWeek([at(1, '2027-01-17', '10:00', '11:00')], '2027-01-11');
  assert.deepEqual(week.days.map(({ date }) => date.slice(8)), ['11', '12', '13', '14', '15', '16', '17']);
});

test('early and late sessions stretch the hours shown', () => {
  const week = layWeek([at(1, '2027-01-11', '07:30', '08:00'), at(2, '2027-01-12', '19:00', '20:15')], '2027-01-11');
  assert.deepEqual([week.fromHour, week.toHour], [7, 21]);
});

test('in the week the clocks change, sessions stay at their time on the wall', () => {
  const week = layWeek([
    session(1, '2027-03-12T10:00:00-08:00', '2027-03-12T10:30:00-08:00'),
    session(2, '2027-03-14T10:00:00-07:00', '2027-03-14T10:30:00-07:00')
  ], '2027-03-08');
  assert.deepEqual([week.days[4], week.days[6]].map((day) => day?.sessions[0]?.start), [600, 600]);
});

test('a session running over the hour the clocks go back keeps its real length', () => {
  const week = layWeek([session(1, '2027-11-07T01:30:00-07:00', '2027-11-07T01:30:00-08:00')], '2027-11-01');
  assert.deepEqual(week.days[6]?.sessions.map(({ start, minutes }) => [start, minutes]), [[90, 60]]);
});

test('a cancelled session gives way to an open one at the same time, and shows otherwise', () => {
  const week = layWeek([
    at(1, '2027-01-11', '10:00', '10:30', 'CANCELLED'),
    at(2, '2027-01-11', '10:00', '11:00'),
    at(3, '2027-01-11', '12:00', '12:30', 'CANCELLED')
  ], '2027-01-11');
  assert.deepEqual(week.days[0]?.sessions.map(({ session: { slotId } }) => slotId), [2, 3]);
});

const hours = { dayOfWeek: 'TUESDAY' as const, startTime: '14:00', endTime: '16:00', startDate: '2027-01-19', endDate: '2027-05-18',
  slotMinutes: '30' };

const MORNING = '2027-01-11T08:00';

test('publishing counts the sessions each week and in all, with the first and last day', () => {
  assert.deepEqual(publishPlan(hours, MORNING), { perDay: 4, days: 18, total: 72, first: '2027-01-19', last: '2027-05-18' });
  assert.deepEqual(publishPlan({ ...hours, startDate: '2027-01-13', endDate: '2027-01-31' }, MORNING),
    { perDay: 4, days: 2, total: 8, first: '2027-01-19', last: '2027-01-26' });
});

test('days and hours already gone make no sessions', () => {
  assert.deepEqual(publishPlan(hours, '2027-05-12T08:00'), { perDay: 4, days: 1, total: 4, first: '2027-05-18', last: '2027-05-18' });
  assert.deepEqual(publishPlan({ ...hours, endDate: '2027-01-26' }, '2027-01-19T14:30'),
    { perDay: 4, days: 2, total: 6, first: '2027-01-19', last: '2027-01-26' });
  assert.deepEqual(publishPlan({ ...hours, endDate: '2027-01-26' }, '2027-01-19T15:30'),
    { perDay: 4, days: 1, total: 4, first: '2027-01-26', last: '2027-01-26' });
});

test('what the server would refuse is explained instead of counted', () => {
  const problem = (change: Partial<typeof hours>, now = MORNING) => publishPlan({ ...hours, ...change }, now);
  assert.deepEqual(problem({ endTime: '15:50' }), { problem: 'These times don’t divide evenly into 30-minute sessions.' });
  assert.deepEqual(problem({ endTime: '13:00' }), { problem: 'The end time must be after the start time.' });
  assert.deepEqual(problem({ endDate: '2027-01-18' }), { problem: 'The last date must not be before the first date.' });
  assert.deepEqual(problem({ endDate: '2027-07-21' }), { problem: 'You can publish at most 26 weeks at a time.' });
  assert.equal('problem' in (problem({ endDate: '2027-07-20' }) ?? {}), false);
  assert.deepEqual(problem({ endDate: '2027-01-19' }, '2027-01-19T16:00'), { problem: 'No upcoming Tuesday falls within these dates.' });
  assert.deepEqual(problem({ startDate: '2027-01-20', endDate: '2027-01-24' }), { problem: 'No upcoming Tuesday falls within these dates.' });
});

test('there is nothing to say until the form is filled in', () => {
  for (const change of [{ startTime: '' }, { endTime: '' }, { startDate: '' }, { endDate: '' }, { slotMinutes: '0' }, { slotMinutes: '' }]) {
    assert.equal(publishPlan({ ...hours, ...change }, MORNING), null);
  }
});
