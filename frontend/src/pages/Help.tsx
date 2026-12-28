import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { helpQuery } from '../api/queries.ts';
import Loaded from '../components/Loaded';
import Sunrise from '../components/Sunrise';
import TesterNotice from '../components/TesterNotice';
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
        <section aria-labelledby="tester-notice" className={`${CARD} space-y-3`}>
          <h2 id="tester-notice" className={SECTION_TITLE}>Tester privacy notice</h2>
          <TesterNotice />
        </section>
      </main>
    </div>
  );
}

export default Help;
