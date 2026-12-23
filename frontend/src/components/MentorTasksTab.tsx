import { useQuery } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { KEYS, mentorProfileQuery } from '../api/queries.ts';
import useSave from '../api/useSave.ts';
import { isCategory, type Category, type TaskRequest, type TaskResponse } from '../api/schemas.ts';
import taskService from '../services/taskService';
import type { Notify } from '../utils/notice';
import withNotice from '../utils/withNotice';
import Loaded from './Loaded';
import NeedsApproval from './NeedsApproval';
import { INPUT_CLASS } from '../utils/inputClass';
import { CARD, DANGER_BUTTON, MAIN_BUTTON, QUIET_BUTTON, SECTION_TITLE } from '../utils/styles';
import ConfirmDialog from './ConfirmDialog';
import Field from './Field';

type TaskForm = Omit<TaskRequest, 'duration'> & { duration: string };

const CATEGORY: Record<Category, string> = {
  RESUME_REVIEW: 'Resume Review',
  MOCK_INTERVIEW: 'Mock Interview',
  CAREER_ADVICE: 'Career Advice',
  OFFICE_HOURS: 'Office Hours',
  TUTORING: 'Tutoring'
};

const EMPTY_FORM: TaskForm = { title: '', description: '', duration: '', category: 'RESUME_REVIEW' };

function MentorTasksTab({ onNotice }: { onNotice: Notify }) {
  const profile = useQuery(mentorProfileQuery);
  const [form, setForm] = useState(EMPTY_FORM);
  const [editing, setEditing] = useState<TaskResponse | null>(null);
  const [deleting, setDeleting] = useState<TaskResponse | null>(null);
  const affected = [KEYS.mentorProfile, KEYS.bookings];
  const save = useSave(
    (task: TaskRequest) => (editing ? taskService.updateTask(editing.taskId, task) : taskService.createTask(task)),
    affected
  );
  const remove = useSave(taskService.deleteTask, affected);

  const tutoring = editing !== null && editing.course !== null;

  const startOver = () => {
    setEditing(null);
    setForm(EMPTY_FORM);
  };

  const handleSubmit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    return withNotice(onNotice, 'Failed to save topic', async () => {
      await save.mutateAsync({ ...form, duration: parseInt(form.duration) });
      startOver();
      return editing ? 'Topic saved.' : 'Topic added.';
    });
  };

  const handleEdit = (task: TaskResponse) => {
    setEditing(task);
    setForm({
      title: task.title,
      description: task.description,
      duration: task.duration.toString(),
      category: task.category
    });
  };

  return (
    <Loaded query={profile} what="your topics">
      {(data) => {
        if (data?.approvalStatus !== 'APPROVED') {
          return <NeedsApproval to="add topics" status={data?.approvalStatus} />;
        }
        const tasks = data.tasks ?? [];
        return (
          <div className="space-y-8 min-w-0">
            <section className="space-y-3.5">
              <h2 className={SECTION_TITLE}>Your topics</h2>
              {tasks.length === 0 ? (
                !profile.isError && <p>No topics yet. Add one to get started!</p>
              ) : (
                <ul className={`${CARD} py-1!`}>
                  {tasks.map((task) => (
                    <li key={task.taskId} className="py-5 border-t border-line first:border-t-0 space-y-2">
                      <div className="flex flex-wrap items-start justify-between gap-3">
                        <div className="flex-1 basis-48 min-w-0 break-words">
                          <h3 className="text-lg font-bold">{task.title}</h3>
                          <p className="text-mauve">{task.description}</p>
                          <p className="text-mauve">{task.duration} min, {CATEGORY[task.category]}</p>
                        </div>
                        <div className="flex gap-2">
                          <button type="button" onClick={() => handleEdit(task)} className={QUIET_BUTTON}>Edit</button>
                          {!task.course && (
                            <button type="button" onClick={() => setDeleting(task)} className={DANGER_BUTTON}>Delete</button>
                          )}
                        </div>
                      </div>
                      {task.course && <p className="text-mauve">Drop the course to stop offering this.</p>}
                    </li>
                  ))}
                </ul>
              )}
            </section>
            <section className={`${CARD} space-y-4`}>
              <h2 className={SECTION_TITLE}>{tutoring ? editing.title : editing ? 'Edit topic' : 'Add a topic'}</h2>
              <form onSubmit={handleSubmit} className="space-y-4">
                {!tutoring && (
                  <Field label="Title *">
                    <input
                      type="text"
                      required
                      value={form.title}
                      onChange={(e) => setForm({ ...form, title: e.target.value })}
                      placeholder="e.g., Resume Review Session"
                      className={INPUT_CLASS}
                    />
                  </Field>
                )}
                <Field label="Description *">
                  <textarea
                    rows={3}
                    required
                    value={form.description}
                    onChange={(e) => setForm({ ...form, description: e.target.value })}
                    placeholder="Describe what this session includes..."
                    className={INPUT_CLASS}
                  />
                </Field>
                <div className="grid sm:grid-cols-2 gap-4">
                  <Field label="Minutes *">
                    <input
                      type="number"
                      required
                      value={form.duration}
                      onChange={(e) => setForm({ ...form, duration: e.target.value })}
                      placeholder="e.g., 30"
                      className={INPUT_CLASS}
                    />
                  </Field>
                  {!tutoring && (
                    <Field label="Category *">
                      <select
                        required
                        value={form.category}
                        onChange={(e) => {
                          const category = e.target.value;
                          if (isCategory(category)) setForm({ ...form, category });
                        }}
                        className={INPUT_CLASS}
                      >
                        <option value="RESUME_REVIEW">Resume Review</option>
                        <option value="MOCK_INTERVIEW">Mock Interview</option>
                        <option value="CAREER_ADVICE">Career Advice</option>
                        <option value="OFFICE_HOURS">Office Hours</option>
                      </select>
                    </Field>
                  )}
                </div>
                <div className="flex flex-wrap gap-2">
                  {editing && (
                    <button type="button" onClick={startOver} className={`${QUIET_BUTTON} min-h-12`}>Back</button>
                  )}
                  <button type="submit" disabled={save.isPending} className={MAIN_BUTTON}>
                    {save.isPending ? 'Saving...' : editing ? 'Save topic' : 'Add topic'}
                  </button>
                </div>
              </form>
            </section>
            {deleting && (
              <ConfirmDialog
                title="Delete this topic?"
                text={`Students won’t be able to choose “${deleting.title}”. Sessions already booked for it will go ahead.`}
                confirm="Delete topic"
                keep="Keep it"
                failure="Failed to delete topic"
                onConfirm={async () => {
                  await remove.mutateAsync(deleting.taskId);
                  return 'Topic deleted.';
                }}
                onNotice={onNotice}
                onClose={() => setDeleting(null)}
              />
            )}
          </div>
        );
      }}
    </Loaded>
  );
}

export default MentorTasksTab;
