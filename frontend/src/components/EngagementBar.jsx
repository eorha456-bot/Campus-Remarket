import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { getEngagementState, toggleEngagement } from '../api/social.js';

export default function EngagementBar({ type, id, session, compact = false }) {
  const queryClient = useQueryClient();
  const key = `${type}:${id}`;
  const stateQuery = useQuery({
    queryKey: ['engagement', key, session?.member?.id ?? 'guest'],
    queryFn: async () => {
      const rows = await getEngagementState([key]);
      return rows[0] || { type, id, likeCount: 0, liked: false, available: true };
    },
    enabled: Boolean(id),
  });

  const toggle = useMutation({
    mutationFn: (active) => toggleEngagement(type, id, 'like', active),
    onSuccess: (updated) => {
      queryClient.setQueryData(['engagement', key, session?.member?.id ?? 'guest'], updated);
      queryClient.invalidateQueries({ queryKey: ['engagement-batch'] });
      queryClient.invalidateQueries({ queryKey: ['my-likes'] });
    },
  });

  const data = stateQuery.data || { likeCount: 0, liked: false };
  const canInteract = Boolean(session?.authenticated);

  return (
    <div className={`engagement-bar ${compact ? 'compact' : ''}`}>
      <button
        type="button"
        className={`button small ${data.liked ? 'active-like' : ''}`}
        disabled={!canInteract || toggle.isPending}
        aria-pressed={Boolean(data.liked)}
        title={canInteract ? (data.liked ? '좋아요 취소' : '좋아요') : '로그인 후 이용할 수 있어요'}
        onClick={(event) => {
          event.preventDefault();
          event.stopPropagation();
          toggle.mutate(!data.liked);
        }}
      >
        {data.liked ? '♥' : '♡'} {compact ? (data.likeCount ?? 0) : `좋아요 ${data.likeCount ?? 0}`}
      </button>
    </div>
  );
}
