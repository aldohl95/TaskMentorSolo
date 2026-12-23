import { useQuery } from '@tanstack/react-query';
import { Activity } from 'react';
import { mentorBookingsQuery, mentorProfileQuery, mySlotsQuery } from '../api/queries.ts';
import type { Notify } from '../utils/notice';
import { PAGE_TITLE } from '../utils/styles';
import Loaded from './Loaded';
import MentorBookings from './MentorBookings';
import MentorWeek from './MentorWeek';
import NeedsApproval from './NeedsApproval';
import PublishTimes from './PublishTimes';

interface MentorScheduleProps {
  adding: boolean;
  onAdding: (adding: boolean) => void;
  onNotice: Notify;
}

function MentorSchedule({ adding, onAdding, onNotice }: MentorScheduleProps) {
  const profile = useQuery(mentorProfileQuery);
  const slots = useQuery(mySlotsQuery);
  const bookings = useQuery(mentorBookingsQuery);
  const calendarMissing = slots.isError && !slots.data;
  if (profile.isError && profile.data === undefined) {
    return (
      <div className="space-y-7">
        <h1 className={PAGE_TITLE}>Schedule</h1>
        <Loaded query={profile} what="your profile">{() => null}</Loaded>
        <MentorBookings all bookings={bookings} />
      </div>
    );
  }
  return (
    <Loaded query={profile} what="your profile">
      {(data) => {
        if (data?.approvalStatus !== 'APPROVED') {
          return (
            <div className="space-y-7">
              <h1 className={PAGE_TITLE}>Schedule</h1>
              <NeedsApproval to="publish hours" status={data?.approvalStatus} />
              <MentorBookings all bookings={bookings} />
            </div>
          );
        }
        const courses = (data.tasks ?? []).flatMap(({ course }) => (course ? [course] : []));
        return (
          <>
            <Activity mode={adding ? 'visible' : 'hidden'}>
              <PublishTimes courses={courses} onDone={() => onAdding(false)} onNotice={onNotice} />
            </Activity>
            <Activity mode={adding ? 'hidden' : 'visible'}>
              <div className="space-y-10">
                <Loaded query={slots} what="your sessions">
                  {(loaded) => (
                    <MentorWeek
                      slots={loaded}
                      courses={courses}
                      bookings={bookings.data}
                      onAdd={() => {
                        onNotice(null);
                        onAdding(true);
                      }}
                      onNotice={onNotice}
                    />
                  )}
                </Loaded>
                <MentorBookings all={calendarMissing} bookings={bookings} />
              </div>
            </Activity>
          </>
        );
      }}
    </Loaded>
  );
}

export default MentorSchedule;
