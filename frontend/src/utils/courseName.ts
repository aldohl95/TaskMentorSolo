export const courseName = ({ subject, number }: { subject: string; number: string }) => `${subject} ${number}`;

export const stillApproved = <Id>(picked: Id[], courses: { courseId: Id }[]) =>
  picked.filter((id) => courses.some(({ courseId }) => courseId === id));

export const courseNames = (courses: { subject: string; number: string }[]) => courses.map(courseName).join(', ');
