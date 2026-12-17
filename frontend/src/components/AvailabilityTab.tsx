import { useEffect, useState, type ChangeEvent, type FormEvent, type ReactNode } from 'react';
import availabilityService from '../services/availabilityService';
import getErrorMessage from '../utils/errorMessage';
import { campusDate, campusTimeRange, groupByCampusDate } from '../utils/campusTime';
import type { DayOfWeek, MeetingMode, SlotResponse } from '../types/api.ts';

const DAYS: DayOfWeek[] = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];
const INPUT_CLASS =
  'w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500';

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

function Field({ label, children }: { label: string; children: ReactNode }) {
  return (
    <label className="block text-sm font-medium text-gray-700">
      <span className="block mb-1">{label}</span>
      {children}
    </label>
  );
}

function AvailabilityTab({ onSessionCancelled }: { onSessionCancelled?: () => void }) {
  const [form, setForm] = useState<RuleForm>(EMPTY_FORM);
  const [slots, setSlots] = useState<SlotResponse[] | null>(null);
  const [saving, setSaving] = useState(false);
  const [message, setMessage] = useState({ type: '', text: '' });

  const loadSlots = async () => {
    try {
      setSlots(await availabilityService.getMyUpcomingSlots());
    } catch (error) {
      setMessage({ type: 'error', text: getErrorMessage(error, 'Failed to load your slots') });
    }
  };

  useEffect(() => {
    loadSlots();
  }, []);

  const update = (e: ChangeEvent<HTMLInputElement | HTMLSelectElement>) =>
    setForm({ ...form, [e.target.name]: e.target.value });

  const handleSubmit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    setSaving(true);
    setMessage({ type: '', text: '' });
    try {
      const published = await availabilityService.publish({
        ...form,
        slotMinutes: Number(form.slotMinutes),
        capacity: Number(form.capacity)
      });
      setMessage({ type: 'success', text: `Published ${published.slots.length} slots.` });
      setForm(EMPTY_FORM);
      await loadSlots();
    } catch (error) {
      setMessage({ type: 'error', text: getErrorMessage(error, 'Failed to publish availability') });
    } finally {
      setSaving(false);
    }
  };

  const handleCancelSession = async (slot: SlotResponse) => {
    const reason = window.prompt('Cancel this session? Tell your students why. They will see your reason.', '');
    if (reason === null) return;
    setMessage({ type: '', text: '' });
    try {
      await availabilityService.cancelSession(slot.slotId, reason.trim());
      setMessage({ type: 'success', text: 'Session cancelled. Its bookings were cancelled too.' });
      onSessionCancelled?.();
    } catch (error) {
      setMessage({ type: 'error', text: getErrorMessage(error, 'Failed to cancel the session') });
    }
    await loadSlots();
  };

  const inPerson = form.mode === 'IN_PERSON';

  return (
    <div>
      {message.text && (
        <div
          role="status"
          className={`mb-4 p-4 rounded ${message.type === 'success' ? 'bg-green-50 text-green-800' : 'bg-red-50 text-red-800'}`}
        >
          {message.text}
        </div>
      )}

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
            <Field label="Students per slot *">
              <input type="number" name="capacity" required min={1} max={50} value={form.capacity} onChange={update} className={INPUT_CLASS} />
            </Field>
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
          <button
            type="submit"
            disabled={saving}
            className="w-full py-2 px-4 bg-indigo-600 text-white rounded-md hover:bg-indigo-700 disabled:opacity-50"
          >
            {saving ? 'Publishing...' : 'Publish Slots'}
          </button>
        </form>
      </div>

      <div className="bg-white shadow rounded-lg p-6">
        <h2 className="text-2xl font-bold mb-6">Your Upcoming Slots</h2>
        {slots?.length === 0 && <p className="text-gray-600">No upcoming slots.</p>}
        <div className="space-y-6">
          {groupByCampusDate(slots || []).map((day) => (
            <div key={day[0].slotId}>
              <h3 className="font-semibold text-gray-900 mb-2">{campusDate(day[0].startsAt)}</h3>
              <ul className="divide-y divide-gray-200 border border-gray-200 rounded-lg">
                {day.map((slot) => (
                  <li key={slot.slotId} className="px-4 py-2 flex flex-wrap justify-between gap-x-4 text-sm text-gray-700">
                    <span className="font-medium">{campusTimeRange(slot.startsAt, slot.endsAt)}</span>
                    <span>{slot.mode === 'IN_PERSON' ? `${slot.building} ${slot.room}` : 'Online'}</span>
                    {slot.status === 'CANCELLED' ? (
                      <span className="text-gray-500">Cancelled</span>
                    ) : (
                      <span className="flex gap-4">
                        <span>{slot.bookedCount} of {slot.capacity} booked</span>
                        <button
                          onClick={() => handleCancelSession(slot)}
                          className="text-red-700 underline hover:text-red-800"
                        >
                          Cancel session
                        </button>
                      </span>
                    )}
                  </li>
                ))}
              </ul>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}

export default AvailabilityTab;
