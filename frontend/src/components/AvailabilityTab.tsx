import { useQuery } from '@tanstack/react-query';
import { useState, type ChangeEvent, type FormEvent } from 'react';
import { KEYS, mySlotsQuery } from '../api/queries.ts';
import useSave from '../api/useSave.ts';
import availabilityService from '../services/availabilityService';
import type { Notify } from '../utils/notice';
import withNotice from '../utils/withNotice';
import { campusDate, groupByCampusDate } from '../utils/campusTime';
import type { CourseId, CourseTag, DayOfWeek, MeetingMode, SlotId, SlotResponse } from '../api/schemas.ts';
import { stillApproved } from '../utils/courseName';
import { INPUT_CLASS } from '../utils/inputClass';
import Field from './Field';
import Loaded from './Loaded';
import SlotRow from './SlotRow';
import TopicChoice from './TopicChoice';

const DAYS: DayOfWeek[] = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];

interface RuleForm {
  dayOfWeek: DayOfWeek;
  startTime: string;
  endTime: string;
  startDate: string;
  endDate: string;
  slotMinutes: string;
  capacity: string;
  mode: MeetingMode;
  building: string;
  room: string;
  meetingLink: string;
}

const EMPTY_FORM: RuleForm = {
  dayOfWeek: 'MONDAY',
  startTime: '',
  endTime: '',
  startDate: '',
  endDate: '',
  slotMinutes: '30',
  capacity: '1',
  mode: 'IN_PERSON',
  building: '',
  room: '',
  meetingLink: ''
};

function AvailabilityTab({ courses, onNotice }: { courses: CourseTag[]; onNotice: Notify }) {
  const [form, setForm] = useState<RuleForm>(EMPTY_FORM);
  const [picked, setPicked] = useState<CourseId[] | null>(null);
  const [wantsDropIn, setWantsDropIn] = useState(false);
  const isGroup = Number(form.capacity) > 1;
  const courseIds = isGroup && picked ? stillApproved(picked, courses) : null;
  const listsCourses = courseIds !== null && courseIds.length > 0;
  const dropIn = wantsDropIn && listsCourses;
  const slots = useQuery(mySlotsQuery);
  const publish = useSave(availabilityService.publish, [KEYS.slots, KEYS.mentorProfile]);
  const cancelSession = useSave(
    ({ slotId, reason }: { slotId: SlotId; reason: string }) => availabilityService.cancelSession(slotId, reason),
    [KEYS.slots, KEYS.bookings, KEYS.mentorProfile, KEYS.courses]
  );

  const update = (e: ChangeEvent<HTMLInputElement | HTMLSelectElement>) =>
    setForm({ ...form, [e.target.name]: e.target.value });

  const handleSubmit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    return withNotice(onNotice, 'Failed to publish availability', async () => {
      const published = await publish.mutateAsync({
        ...form,
        slotMinutes: Number(form.slotMinutes),
        capacity: Number(form.capacity),
        courseIds,
        dropIn
      });
      setForm(EMPTY_FORM);
      setPicked(null);
      setWantsDropIn(false);
      return `Published ${published.slots.length} slots.`;
    });
  };

  const handleCancelSession = (slot: SlotResponse) => {
    const reason = window.prompt('Cancel this session? Tell your students why. They will see your reason.', '');
    if (reason === null) return;
    return withNotice(onNotice, 'Failed to cancel the session', async () => {
      await cancelSession.mutateAsync({ slotId: slot.slotId, reason: reason.trim() });
      return 'Session cancelled. Its bookings were cancelled too.';
    });
  };

  const inPerson = form.mode === 'IN_PERSON';

  return (
    <div>
      <div className="bg-white shadow rounded-lg p-6 mb-6">
        <h2 className="text-2xl font-bold mb-2">Publish Weekly Availability</h2>
        <p className="text-sm text-gray-600 mb-6">All times are campus time.</p>
        <form onSubmit={handleSubmit} className="space-y-4">
          <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
            <Field label="Every *">
              <select name="dayOfWeek" value={form.dayOfWeek} onChange={update} className={INPUT_CLASS}>
                {DAYS.map((day) => (
                  <option key={day} value={day}>{day[0] + day.slice(1).toLowerCase()}</option>
                ))}
              </select>
            </Field>
            <Field label="From *">
              <input type="time" name="startTime" required value={form.startTime} onChange={update} className={INPUT_CLASS} />
            </Field>
            <Field label="To *">
              <input type="time" name="endTime" required value={form.endTime} onChange={update} className={INPUT_CLASS} />
            </Field>
          </div>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <Field label="First date *">
              <input type="date" name="startDate" required value={form.startDate} onChange={update} className={INPUT_CLASS} />
            </Field>
            <Field label="Last date *">
              <input type="date" name="endDate" required min={form.startDate} value={form.endDate} onChange={update} className={INPUT_CLASS} />
            </Field>
            <Field label="Slot length (minutes) *">
              <input type="number" name="slotMinutes" required min={15} max={180} value={form.slotMinutes} onChange={update} className={INPUT_CLASS} />
            </Field>
            {!dropIn && (
              <Field label="Students per slot *">
                <input type="number" name="capacity" required min={1} max={50} value={form.capacity} onChange={update} className={INPUT_CLASS} />
              </Field>
            )}
          </div>
          <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
            <Field label="Meeting type *">
              <select name="mode" value={form.mode} onChange={update} className={INPUT_CLASS}>
                <option value="IN_PERSON">In person</option>
                <option value="ONLINE">Online</option>
              </select>
            </Field>
            {inPerson ? (
              <>
                <Field label="Hall *">
                  <input name="building" required maxLength={100} value={form.building} onChange={update} className={INPUT_CLASS} />
                </Field>
                <Field label="Room *">
                  <input name="room" required maxLength={50} value={form.room} onChange={update} className={INPUT_CLASS} />
                </Field>
              </>
            ) : (
              <Field label="Meeting link *">
                <input type="url" name="meetingLink" required maxLength={500} value={form.meetingLink} onChange={update} className={INPUT_CLASS} />
              </Field>
            )}
          </div>
          {isGroup && (courses.length > 0 || courseIds) && (
            <TopicChoice name="publish-topics" courses={courses} chosen={courseIds} onChoose={setPicked} />
          )}
          {listsCourses && (
            <label className="flex items-center gap-2 text-sm text-gray-700">
              <input type="checkbox" checked={wantsDropIn} onChange={(e) => setWantsDropIn(e.target.checked)} />
              <span>Drop-in: students turn up and check in with a code, with no bookings or seat limit</span>
            </label>
          )}
          <button
            type="submit"
            disabled={publish.isPending || courseIds?.length === 0}
            className="w-full py-2 px-4 bg-indigo-600 text-white rounded-md hover:bg-indigo-700 disabled:opacity-50"
          >
            {publish.isPending ? 'Publishing...' : 'Publish Slots'}
          </button>
        </form>
      </div>

      <div className="bg-white shadow rounded-lg p-6">
        <h2 className="text-2xl font-bold mb-6">Your Upcoming Slots</h2>
        <Loaded query={slots} what="your slots">
          {(loaded) =>
            loaded.length === 0 ? (
              <p className="text-gray-600">No upcoming slots.</p>
            ) : (
              <div className="space-y-6">
                {groupByCampusDate(loaded).map((day) => (
                  <div key={day[0].slotId}>
                    <h3 className="font-semibold text-gray-900 mb-2">{campusDate(day[0].startsAt)}</h3>
                    <ul className="divide-y divide-gray-200 border border-gray-200 rounded-lg">
                      {day.map((slot) => (
                        <SlotRow
                          key={slot.slotId}
                          slot={slot}
                          courses={courses}
                          onNotice={onNotice}
                          onCancel={() => handleCancelSession(slot)}
                        />
                      ))}
                    </ul>
                  </div>
                ))}
              </div>
            )
          }
        </Loaded>
      </div>
    </div>
  );
}

export default AvailabilityTab;
