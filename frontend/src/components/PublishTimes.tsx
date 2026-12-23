import { useState, type ChangeEvent, type FormEvent } from 'react';
import { KEYS } from '../api/queries.ts';
import { DAYS_OF_WEEK, type CourseId, type CourseTag, type DayOfWeek, type MeetingMode } from '../api/schemas.ts';
import useSave from '../api/useSave.ts';
import availabilityService from '../services/availabilityService';
import { count } from '../utils/bookingOutcome';
import { browserClock, campusShortDate } from '../utils/campusTime';
import { stillApproved } from '../utils/courseName';
import { dayName } from '../utils/dayName';
import { INPUT_CLASS } from '../utils/inputClass';
import type { Notify } from '../utils/notice';
import { CARD, MAIN_BUTTON, PAGE_TITLE, PEACH_CARD, SECTION_TITLE, TALL_QUIET_BUTTON } from '../utils/styles';
import { publishPlan } from '../utils/week';
import withNotice from '../utils/withNotice';
import Field from './Field';
import TopicChoice from './TopicChoice';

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

interface PublishTimesProps {
  courses: CourseTag[];
  onDone: () => void;
  onNotice: Notify;
}

function PublishTimes({ courses, onDone, onNotice }: PublishTimesProps) {
  const [form, setForm] = useState<RuleForm>(EMPTY_FORM);
  const [picked, setPicked] = useState<CourseId[] | null>(null);
  const [wantsDropIn, setWantsDropIn] = useState(false);
  const isGroup = Number(form.capacity) > 1;
  const courseIds = isGroup && picked ? stillApproved(picked, courses) : null;
  const listsCourses = courseIds !== null && courseIds.length > 0;
  const dropIn = wantsDropIn && listsCourses;
  const publish = useSave(availabilityService.publish, [KEYS.slots, KEYS.mentorProfile]);
  const plan = publishPlan(form, browserClock(Date.now()));
  const counted = plan && 'total' in plan ? plan : null;

  const update = (e: ChangeEvent<HTMLInputElement | HTMLSelectElement>) =>
    setForm({ ...form, [e.target.name]: e.target.value });

  const handleSubmit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    return withNotice(onNotice, 'Failed to publish your times', async () => {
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
      onDone();
      return `Published ${count(published.slots.length, 'session')}.`;
    });
  };

  const inPerson = form.mode === 'IN_PERSON';

  return (
    <div className="space-y-6">
      <h1 className={PAGE_TITLE}>Add open times</h1>
      <div className="grid lg:grid-cols-[minmax(0,1fr)_20rem] gap-6 items-start">
        <form onSubmit={handleSubmit} className={`${CARD} space-y-5`}>
          <p className="text-mauve">All times are campus time.</p>
          <div className="grid sm:grid-cols-3 gap-4">
            <Field label="Every *">
              <select name="dayOfWeek" value={form.dayOfWeek} onChange={update} className={INPUT_CLASS}>
                {DAYS_OF_WEEK.map((day) => (
                  <option key={day} value={day}>{dayName(day)}</option>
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
          <div className="grid sm:grid-cols-2 gap-4">
            <Field label="First date *">
              <input type="date" name="startDate" required value={form.startDate} onChange={update} className={INPUT_CLASS} />
            </Field>
            <Field label="Last date *">
              <input type="date" name="endDate" required min={form.startDate} value={form.endDate} onChange={update} className={INPUT_CLASS} />
            </Field>
            <Field label="Session length (minutes) *">
              <input type="number" name="slotMinutes" required min={15} max={180} value={form.slotMinutes} onChange={update} className={INPUT_CLASS} />
            </Field>
            {!dropIn && (
              <Field label="Students per session *">
                <input type="number" name="capacity" required min={1} max={50} value={form.capacity} onChange={update} className={INPUT_CLASS} />
              </Field>
            )}
          </div>
          <div className="grid sm:grid-cols-3 gap-4">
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
          {dropIn && !inPerson && <p>Students can see this meeting link without booking.</p>}
          {isGroup && (courses.length > 0 || courseIds) && (
            <TopicChoice name="publish-topics" courses={courses} chosen={courseIds} onChoose={setPicked} />
          )}
          {listsCourses && (
            <label className="flex items-start gap-2.5">
              <input type="checkbox" checked={wantsDropIn} onChange={(e) => setWantsDropIn(e.target.checked)} />
              <span>Drop-in: students turn up and check in with a code, with no bookings or seat limit</span>
            </label>
          )}
          <div className="flex flex-wrap gap-3">
            <button type="submit" disabled={publish.isPending || courseIds?.length === 0} className={MAIN_BUTTON}>
              {publish.isPending ? 'Publishing...' : counted ? `Publish ${count(counted.total, 'session')}` : 'Publish'}
            </button>
            <button type="button" onClick={onDone} className={TALL_QUIET_BUTTON}>Back to schedule</button>
          </div>
        </form>
        <aside aria-live="polite" className={`${PEACH_CARD} space-y-2.5`}>
          <h2 className={SECTION_TITLE}>What you will publish</h2>
          {counted ? (
            <>
              <p className="text-3xl font-extrabold tracking-tight leading-tight">
                {count(counted.perDay, 'session')} every {dayName(form.dayOfWeek)}
              </p>
              <p>{count(counted.days, 'week')}, {count(counted.total, 'session')} in all.</p>
              <p>
                First on {campusShortDate(`${counted.first}T00:00`)}. Last on {campusShortDate(`${counted.last}T00:00`)}.
              </p>
            </>
          ) : (
            <p>{plan && 'problem' in plan ? plan.problem : 'Fill in the day, times and dates to see what you will publish.'}</p>
          )}
        </aside>
      </div>
    </div>
  );
}

export default PublishTimes;
