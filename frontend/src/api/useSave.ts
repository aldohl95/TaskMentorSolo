import { useMutation, useQueryClient, type QueryKey } from '@tanstack/react-query';

export default function useSave<Input, Result>(save: (input: Input) => Promise<Result>, affects: QueryKey[]) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (input: Input) => save(input),
    onSettled: () => {
      affects.forEach((queryKey) => queryClient.invalidateQueries({ queryKey }));
    }
  });
}
