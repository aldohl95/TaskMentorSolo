import { useState } from 'react';
import { KEYS } from '../api/queries.ts';
import useSave from '../api/useSave.ts';
import type { CancelledBookings, CourseResponse } from '../api/schemas.ts';
import courseService from '../services/courseService';
import { courseName } from '../utils/courseName';
import type { Notify } from '../utils/notice';
import withNotice from '../utils/withNotice';
import ReasonForm from './ReasonForm';

interface WithdrawCourseProps {
  course: CourseResponse;
  onNotice: Notify;
  onCancelled: (cancelledBookings: CancelledBookings) => void;
}

function WithdrawCourse({ course, onNotice, onCancelled }: WithdrawCourseProps) {
  const [withdrawing, setWithdrawing] = useState(false);
  const [reason, setReason] = useState('');
  const withdraw = useSave((why: string) => courseService.withdraw(course.courseId, why), [KEYS.adminMentors, KEYS.adminCourses]);
  const name = courseName(course);

  const handleWithdraw = () =>
    withNotice(onNotice, 'Failed to withdraw this course', async () => {
      const { cancelledBookings } = await withdraw.mutateAsync(reason.trim());
      onCancelled(cancelledBookings);
      const next = cancelledBookings.length
        ? 'Contact the students listed here.'
        : 'No students had upcoming bookings for it.';
      return `${name} was withdrawn. ${next}`;
    });

  if (!withdrawing) {
    return (
      <button type="button" onClick={() => setWithdrawing(true)} className="px-4 py-2 border border-red-300 text-red-700 rounded-md hover:bg-red-50 disabled:opacity-50">
        Withdraw {name}
      </button>
    );
  }

  return (
    <div className="pt-2">
      <p>
        All upcoming bookings for {name} will be cancelled. The mentor will read your exact reason. Students won’t see it,
        only “No longer available”.
      </p>
      <ReasonForm
        reason={reason}
        submitLabel="Withdraw course"
        saving={withdraw.isPending}
        onChange={setReason}
        onBack={() => setWithdrawing(false)}
        onSubmit={handleWithdraw}
      />
    </div>
  );
}

export default WithdrawCourse;
