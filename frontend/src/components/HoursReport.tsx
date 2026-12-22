import type { UseQueryResult } from '@tanstack/react-query';
import type { HoursReportResponse, HoursReportRow, ReportRange } from '../api/schemas.ts';
import { campusDate, campusTimeRange } from '../utils/campusTime';
import { collegeIdOrNoId } from '../utils/collegeId';
import { INPUT_CLASS } from '../utils/inputClass';
import type { Notify } from '../utils/notice';
import saveFile from '../utils/saveFile';
import withNotice from '../utils/withNotice';
import Field from './Field';
import Loaded from './Loaded';

const STATUS: Record<HoursReportRow['status'], string> = {
  WAITING: 'Waiting',
  CONFIRMED: 'Confirmed',
  DISPUTED: 'Disputed',
  ADMIN_CONFIRMED: 'Confirmed by an admin',
  REJECTED: 'Rejected',
  UNVERIFIED: 'Unverified'
};

const WHO: Record<HoursReportRow['kind'], (row: HoursReportRow) => string | null> = {
  STUDENT: (row) => row.studentName,
  NOBODY_CAME: () => 'Nobody came',
  NO_CHECK_INS: () => 'No check-ins',
  WALK_INS: (row) => `Unverified walk-ins: ${row.walkIns}`
};

interface HoursReportProps {
  what: string;
  withTutor: boolean;
  report: UseQueryResult<HoursReportResponse>;
  range: ReportRange | null;
  onRangeChange: (range: ReportRange) => void;
  csv: (range: ReportRange | null) => Promise<string>;
  onNotice: Notify;
}

function HoursReport({ what, withTutor, report, range, onRangeChange, csv, onNotice }: HoursReportProps) {
  const shown = range ?? (report.data ? { from: report.data.from, to: report.data.to } : { from: '', to: '' });

  const handleDownload = () =>
    withNotice(onNotice, 'Failed to download the report', async () => {
      const chosen = shown.from && shown.to ? shown : null;
      saveFile(chosen ? `hours-${chosen.from}-to-${chosen.to}.csv` : 'hours.csv', await csv(chosen), 'text/csv');
      return 'Report downloaded.';
    });

  return (
    <section className="space-y-4">
      <div className="flex flex-wrap items-end gap-2">
        <Field label="From">
          <input type="date" value={shown.from} onChange={(e) => onRangeChange({ ...shown, from: e.target.value })} className={INPUT_CLASS} />
        </Field>
        <Field label="To">
          <input type="date" value={shown.to} onChange={(e) => onRangeChange({ ...shown, to: e.target.value })} className={INPUT_CLASS} />
        </Field>
        <button
          type="button"
          onClick={handleDownload}
          className="px-4 py-2 bg-indigo-600 text-white rounded-md hover:bg-indigo-700"
        >
          Download CSV
        </button>
      </div>
      <Loaded query={report} what={what}>
        {({ rows, studentMinutes, tutorMinutes }) => (
          <>
            <p className="font-semibold text-gray-900">
              <span>Student-minutes: {studentMinutes}</span> · <span>Tutor-minutes: {tutorMinutes}</span>
            </p>
            {rows.length === 0 ? (
              <p className="text-gray-600">No logged sessions in these dates.</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="min-w-full text-sm text-left text-gray-700">
                  <thead>
                    <tr>
                      <th className="pr-4">Date</th>
                      <th className="pr-4">Time</th>
                      {withTutor && <th className="pr-4">Tutor</th>}
                      <th className="pr-4">Course</th>
                      <th className="pr-4">Student</th>
                      <th className="pr-4">College ID</th>
                      <th className="pr-4">Minutes</th>
                      <th className="pr-4">Status</th>
                      <th>Counted</th>
                    </tr>
                  </thead>
                  <tbody>
                    {rows.map((row, index) => (
                      <tr key={`${row.slotId}-${index}`} className="border-t">
                        <td className="pr-4">{campusDate(row.startsAt)}</td>
                        <td className="pr-4">{campusTimeRange(row)}</td>
                        {withTutor && <td className="pr-4">{row.tutorName}</td>}
                        <td className="pr-4">{row.course}</td>
                        <td className="pr-4">{WHO[row.kind](row)}</td>
                        <td className="pr-4">{row.kind === 'STUDENT' ? collegeIdOrNoId(row.collegeId) : ''}</td>
                        <td className="pr-4">{row.minutes}</td>
                        <td className="pr-4">{STATUS[row.status]}</td>
                        <td>{row.counted ? 'Yes' : 'No'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </>
        )}
      </Loaded>
    </section>
  );
}

export default HoursReport;
