interface AvatarProps {
  person: { firstName: string; lastName: string };
  photoUrl?: string | null;
  large?: boolean;
}

function Avatar({ person, photoUrl, large = false }: AvatarProps) {
  const size = large ? 'size-14 text-lg' : 'size-11';
  return photoUrl ? (
    <img src={photoUrl} alt="" className={`${size} shrink-0 rounded-full object-cover`} />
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
