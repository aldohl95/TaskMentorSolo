import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { helpQuery } from '../api/queries.ts';
import Loaded from '../components/Loaded';
import Sunrise from '../components/Sunrise';
import { CARD, LINK, PAGE_TITLE, SECTION_TITLE } from '../utils/styles';

const LIST = 'list-disc pl-5 space-y-2';

function Help() {
  const help = useQuery(helpQuery);
  return (
    <div className="relative overflow-hidden min-h-screen bg-linear-to-b from-dawn to-sand px-4 pt-10 pb-56 sm:pb-72">
      <Sunrise />
      <main className="relative max-w-2xl mx-auto space-y-6">
        <p><Link to="/dashboard" className={LINK}>Back to TaskMentor</Link></p>
        <h1 className={PAGE_TITLE}>Help and privacy</h1>
        <section aria-labelledby="get-help" className={`${CARD} space-y-3`}>
          <h2 id="get-help" className={SECTION_TITLE}>Get help</h2>
          <Loaded query={help} what="the support address">
            {({ supportEmail }) => (
              <p>
                Email <a href={`mailto:${supportEmail}`} className={`${LINK} break-words`}>{supportEmail}</a>. You’ll get an answer
                within one school day.
              </p>
            )}
          </Loaded>
          <p>
            If someone makes you feel unsafe, tell us and we’ll look into it the same day. In an emergency, call 911.
          </p>
        </section>
        <section aria-labelledby="rules" className={`${CARD} space-y-3`}>
          <h2 id="rules" className={SECTION_TITLE}>Rules</h2>
          <ul className={LIST}>
            <li>Treat each other with respect.</li>
            <li>Meet in a public place on campus, or online.</li>
            <li>Mentors explain and guide. They don’t do graded work for you.</li>
            <li>Cancel if you can’t come, so someone else can have the time.</li>
          </ul>
          <p>We can remove anyone who breaks these rules.</p>
        </section>
        <section aria-labelledby="your-information" className={`${CARD} space-y-3`}>
          <h2 id="your-information" className={SECTION_TITLE}>Your information</h2>
          <p>TaskMentor is run by Tevita Mathias, not by the college.</p>
          <ul className={LIST}>
            <li>
              <strong>What we keep:</strong> your email, name, profile, bookings and messages. For tutoring, also your college ID and
              the hours you attended.
            </li>
            <li>
              <strong>Who sees it:</strong> mentors you book see your name, email, profile and message. Your tutor and administrators
              see your college ID with your tutoring hours. The department may get a report of those hours. Whoever runs TaskMentor can
              see everything except your password.
            </li>
            <li>
              <strong>What we don’t do:</strong> we don’t sell your information, show ads or track you. We use one cookie, to keep you
              logged in.
            </li>
            <li>
              <strong>Where it is:</strong> on Amazon Web Services, in the United States, which also sends our emails.
            </li>
            <li>
              <strong>How long:</strong> we delete it 30 days after the pilot ends. Backups are gone a week later.
            </li>
            <li>
              <strong>To see, fix or delete it sooner:</strong> email us.
            </li>
          </ul>
        </section>
      </main>
    </div>
  );
}

export default Help;
