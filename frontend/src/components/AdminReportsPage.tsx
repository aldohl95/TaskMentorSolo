import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { adminMentorsQuery, allHoursReportQuery } from '../api/queries.ts';
import { MentorIdSchema, type MentorId, type ReportRange } from '../api/schemas.ts';
import reportService from '../services/reportService';
import { INPUT_CLASS } from '../utils/inputClass';
import type { Notify } from '../utils/notice';
import { PAGE_TITLE } from '../utils/styles';
import Field from './Field';
import HoursReport from './HoursReport';

function AdminReportsPage({ onNotice }: { onNotice: Notify }) {
  const [mentorId, setMentorId] = useState<MentorId | null>(null);
  const [range, setRange] = useState<ReportRange | null>(null);
  const approved = useQuery(adminMentorsQuery('APPROVED'));
  const removed = useQuery(adminMentorsQuery('REMOVED'));
  const report = useQuery(allHoursReportQuery(range, mentorId));
  const tutors = [
    ...(approved.data ?? []).map((tutor) => ({ tutor, label: `${tutor.firstName} ${tutor.lastName}` })),
    ...(removed.data ?? []).map((tutor) => ({ tutor, label: `${tutor.firstName} ${tutor.lastName} (removed)` }))
  ];
  return (
    <div className="space-y-6">
      <h1 className={PAGE_TITLE}>Tutoring hours</h1>
      <div className="sm:w-80">
        <Field label="Tutor">
          <select
            value={mentorId ?? ''}
            onChange={(e) => setMentorId(e.target.value === '' ? null : MentorIdSchema.parse(Number(e.target.value)))}
            className={INPUT_CLASS}
          >
            <option value="">All tutors</option>
            {tutors.map(({ tutor, label }) => (
              <option key={tutor.mentorId} value={tutor.mentorId}>{label}</option>
            ))}
          </select>
        </Field>
      </div>
      <HoursReport
        what="the report"
        withTutor
        report={report}
        range={range}
        onRangeChange={setRange}
        csv={(chosen) => reportService.allCsv(chosen, mentorId)}
        onNotice={onNotice}
      />
    </div>
  );
}

export default AdminReportsPage;
