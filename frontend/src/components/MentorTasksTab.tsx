import { useQuery } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { KEYS, mentorProfileQuery } from '../api/queries.ts';
import useSave from '../api/useSave.ts';
import { isCategory, type TaskId, type TaskRequest, type TaskResponse } from '../api/schemas.ts';
import taskService from '../services/taskService';
import type { Notify } from '../utils/notice';
import withNotice from '../utils/withNotice';
import Loaded from './Loaded';
import NeedsApproval from './NeedsApproval';

type TaskForm = Omit<TaskRequest, 'duration'> & { duration: string };

const EMPTY_FORM: TaskForm = { title: '', description: '', duration: '', category: 'RESUME_REVIEW' };

function MentorTasksTab({ onNotice }: { onNotice: Notify }) {
  const profile = useQuery(mentorProfileQuery);
  const [form, setForm] = useState(EMPTY_FORM);
  const [editing, setEditing] = useState<TaskResponse | null>(null);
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
    return withNotice(onNotice, 'Failed to save task', async () => {
      await save.mutateAsync({ ...form, duration: parseInt(form.duration) });
      startOver();
      return `Task ${editing ? 'updated' : 'created'} successfully!`;
    });
  };

  const handleDelete = (taskId: TaskId) => {
    if (!window.confirm('Delete this task? Sessions already booked for it will go ahead.')) return;
    return withNotice(onNotice, 'Failed to delete task', async () => {
      await remove.mutateAsync(taskId);
      return 'Task deleted successfully!';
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
    <Loaded query={profile} what="your tasks">
      {(data) => {
        if (data?.approvalStatus !== 'APPROVED') {
          return <NeedsApproval to="add tasks" status={data?.approvalStatus} />;
        }
        const tasks = data.tasks ?? [];
        return (
          <div>
            <div className="bg-white shadow rounded-lg p-6 mb-6">
              <h2 className="text-2xl font-bold mb-6">{tutoring ? editing.title : editing ? 'Edit Task' : 'Create New Task'}</h2>
              <form onSubmit={handleSubmit} className="space-y-4">
                {!tutoring && (
                  <div>
                    <label className="block text-sm font-medium text-gray-700 mb-1">Title *</label>
                    <input
                      type="text"
                      required
                      value={form.title}
                      onChange={(e) => setForm({ ...form, title: e.target.value })}
                      placeholder="e.g., Resume Review Session"
                      className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
                    />
                  </div>
                )}
                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-1">Description *</label>
                  <textarea
                    rows={3}
                    required
                    value={form.description}
                    onChange={(e) => setForm({ ...form, description: e.target.value })}
                    placeholder="Describe what this session includes..."
                    className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
                  />
                </div>
                <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                  <div>
                    <label className="block text-sm font-medium text-gray-700 mb-1">Duration (minutes) *</label>
                    <input
                      type="number"
                      required
                      value={form.duration}
                      onChange={(e) => setForm({ ...form, duration: e.target.value })}
                      placeholder="e.g., 30"
                      className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
                    />
                  </div>
                  {!tutoring && (
                    <div>
                      <label className="block text-sm font-medium text-gray-700 mb-1">Category *</label>
                      <select
                        required
                        value={form.category}
                        onChange={(e) => {
                          const category = e.target.value;
                          if (isCategory(category)) setForm({ ...form, category });
                        }}
                        className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
                      >
                        <option value="RESUME_REVIEW">Resume Review</option>
                        <option value="MOCK_INTERVIEW">Mock Interview</option>
                        <option value="CAREER_ADVICE">Career Advice</option>
                        <option value="OFFICE_HOURS">Office Hours</option>
                      </select>
                    </div>
                  )}
                </div>
                <div className="flex gap-2">
                  {editing && (
                    <button
                      type="button"
                      onClick={startOver}
                      className="flex-1 py-2 px-4 bg-gray-200 text-gray-800 rounded-md hover:bg-gray-300"
                    >
                      Cancel
                    </button>
                  )}
                  <button
                    type="submit"
                    disabled={save.isPending}
                    className="flex-1 py-2 px-4 bg-indigo-600 text-white rounded-md hover:bg-indigo-700 disabled:opacity-50"
                  >
                    {save.isPending ? 'Saving...' : editing ? 'Update Task' : 'Create Task'}
                  </button>
                </div>
              </form>
            </div>

            <div className="bg-white shadow rounded-lg p-6">
              <h2 className="text-2xl font-bold mb-6">Your Tasks</h2>
              {tasks.length === 0 ? (
                !profile.isError && <p className="text-gray-600">No tasks yet. Create one to get started!</p>
              ) : (
                <div className="space-y-4">
                  {tasks.map((task) => (
                    <div key={task.taskId} className="border border-gray-200 rounded-lg p-4">
                      <div className="flex justify-between items-start">
                        <div className="flex-1">
                          <h3 className="font-bold text-lg">{task.title}</h3>
                          <p className="text-sm text-gray-600 mb-2">{task.description}</p>
                          {task.course && (
                            <p className="text-sm text-gray-500 mb-2">Drop the course in Courses to stop offering this.</p>
                          )}
                          <div className="flex gap-4 text-sm text-gray-700">
                            <span><span className="font-semibold">Duration:</span> {task.duration} min</span>
                            <span><span className="font-semibold">Category:</span> {task.category.replace('_', ' ')}</span>
                          </div>
                        </div>
                        <div className="flex gap-2 ml-4">
                          <button
                            onClick={() => handleEdit(task)}
                            className="px-3 py-1 bg-blue-600 text-white rounded hover:bg-blue-700 text-sm"
                          >
                            Edit
                          </button>
                          {!task.course && (
                            <button
                              onClick={() => handleDelete(task.taskId)}
                              className="px-3 py-1 bg-red-600 text-white rounded hover:bg-red-700 text-sm"
                            >
                              Delete
                            </button>
                          )}
                        </div>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        );
      }}
    </Loaded>
  );
}

export default MentorTasksTab;
