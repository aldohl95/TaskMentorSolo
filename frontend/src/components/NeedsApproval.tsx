function NeedsApproval({ to }: { to: string }) {
  return (
    <div className="bg-white shadow rounded-lg p-6 text-gray-700">
      You can {to} once an admin has approved you. See My Profile for where that stands.
    </div>
  );
}

export default NeedsApproval;
