import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { mentorSearchQuery } from '../api/queries.ts';
import type { MentorProfileResponse } from '../api/schemas.ts';
import { describeStanding } from '../utils/standing';
import BookSessionDialog from './BookSessionDialog';
import Loaded from './Loaded';

function FindMentorsTab({ onBooked }: { onBooked: () => void }) {
  const [keyword, setKeyword] = useState('');
  const [searched, setSearched] = useState('');
  const [selected, setSelected] = useState<MentorProfileResponse | null>(null);
  const mentors = useQuery(mentorSearchQuery(searched));

  const handleSearch = () => {
    if (keyword === searched) mentors.refetch();
    else setSearched(keyword);
  };

  const handleBooked = () => {
    setSelected(null);
    onBooked();
  };

  return (
    <div>
      <div className="bg-white shadow rounded-lg p-6 mb-6">
        <div className="flex gap-2">
          <input
            type="text"
            value={keyword}
            onChange={(e) => setKeyword(e.target.value)}
            placeholder="Search by name, company, department, major, expertise..."
            className="flex-1 px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
          />
          <button
            onClick={handleSearch}
            className="px-6 py-2 bg-indigo-600 text-white rounded-md hover:bg-indigo-700 focus:outline-none focus:ring-2 focus:ring-indigo-500"
          >
            Search
          </button>
        </div>
      </div>

      <Loaded query={mentors} what="mentors">
        {(found) =>
          found.length === 0 ? (
            <p className="text-gray-600">No mentors found.</p>
          ) : (
            <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
              {found.map((mentor) => (
                <div key={mentor.mentorId} className="bg-white shadow rounded-lg p-6">
                  <div className="flex items-center mb-4">
                    {mentor.photoUrl ? (
                      <img src={mentor.photoUrl} alt={mentor.firstName} className="w-16 h-16 rounded-full mr-4" />
                    ) : (
                      <div className="w-16 h-16 rounded-full bg-indigo-100 flex items-center justify-center mr-4">
                        <span className="text-xl font-bold text-indigo-600">
                          {mentor.firstName?.[0]}{mentor.lastName?.[0]}
                        </span>
                      </div>
                    )}
                    <div>
                      <h3 className="font-bold text-lg">{mentor.firstName} {mentor.lastName}</h3>
                      <p className="text-sm text-gray-600">{describeStanding(mentor)}</p>
                    </div>
                  </div>
                  <p className="text-sm text-gray-600 mb-4">{mentor.bio?.substring(0, 100)}...</p>
                  {mentor.expertise && (
                    <p className="text-xs text-gray-500 mb-4">
                      <span className="font-semibold">Expertise:</span> {mentor.expertise}
                    </p>
                  )}
                  <button
                    onClick={() => setSelected(mentor)}
                    className="w-full py-2 px-4 bg-indigo-600 text-white rounded-md hover:bg-indigo-700 focus:outline-none focus:ring-2 focus:ring-indigo-500"
                  >
                    Book Session
                  </button>
                </div>
              ))}
            </div>
          )
        }
      </Loaded>

      {selected && (
        <BookSessionDialog
          key={selected.mentorId}
          mentor={selected}
          onClose={() => setSelected(null)}
          onBooked={handleBooked}
        />
      )}
    </div>
  );
}

export default FindMentorsTab;
