interface AvatarProps {
  person: { firstName: string; lastName: string; photoUrl?: string | null };
  large?: boolean;
}

function Avatar({ person, large = false }: AvatarProps) {
  const size = large ? 'size-14 text-lg' : 'size-11';
  return person.photoUrl ? (
    <img src={person.photoUrl} alt="" className={`${size} shrink-0 rounded-full object-cover`} />
  ) : (
    <span
      aria-hidden="true"
      className={`${size} shrink-0 rounded-full bg-lilac-dark flex items-center justify-center font-bold uppercase`}
    >
      {person.firstName[0]}
      {person.lastName[0]}
    </span>
  );
}

export default Avatar;
