import { useQuery } from '@tanstack/react-query';
import { mentorProfileQuery } from '../api/queries.ts';
import type { Notify } from '../utils/notice';
import AvailabilityTab from './AvailabilityTab';
import Loaded from './Loaded';
import NeedsApproval from './NeedsApproval';

function ApprovedAvailability({ onNotice }: { onNotice: Notify }) {
  const profile = useQuery(mentorProfileQuery);
  return (
    <Loaded query={profile} what="your profile">
      {(data) =>
        data?.approvalStatus === 'APPROVED' ? (
          <AvailabilityTab
            courses={(data.tasks ?? []).flatMap(({ course }) => (course ? [course] : []))}
            onNotice={onNotice}
          />
        ) : (
          <NeedsApproval to="publish hours" status={data?.approvalStatus} />
        )
      }
    </Loaded>
  );
}

export default ApprovedAvailability;
