import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  BOARD_CATEGORIES,
  createBoard,
  createComment,
  deleteBoard,
  deleteComment,
  getBoard,
  getBoards,
  getComments,
  updateBoard,
} from '../api/boards.js';
import { getEngagementState, toggleEngagement } from '../api/social.js';
import { ErrorMessage, formatDateTime, Loading } from '../components/Feedback.jsx';
import EngagementBar from '../components/EngagementBar.jsx';

export default function CommunityPage({ session }) {
  const { id } = useParams();
  return id ? <PostDetail postId={id} session={session} /> : <PostList session={session} />;
}

function PostList({ session }) {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [categoryId, setCategoryId] = useState(null);
  const [search, setSearch] = useState('');
  const [sort, setSort] = useState('latest');
  const [showWrite, setShowWrite] = useState(false);
  const [form, setForm] = useState({ categoryId: 10, title: '', content: '' });

  const postsQuery = useQuery({
    queryKey: ['boards', categoryId ?? 'all', session?.member?.id ?? 'guest'],
    queryFn: () => getBoards(categoryId),
  });

  const allPosts = postsQuery.data || [];
  const postTargets = allPosts.slice(0, 100).map((p) => `POST:${p.postId}`);
  const engagementQuery = useQuery({
    queryKey: ['engagement-batch', 'POST', session?.member?.id ?? 'guest', postTargets.join(',')],
    queryFn: async () => {
      const rows = await getEngagementState(postTargets);
      return Object.fromEntries(rows.map((row) => [String(row.id), row]));
    },
    enabled: postTargets.length > 0,
  });

  const toggleLike = useMutation({
    mutationFn: ({ id, active }) => toggleEngagement('POST', id, 'like', active),
    onSuccess: (updated) => {
      const memberKey = session?.member?.id ?? 'guest';
      queryClient.setQueryData(['engagement', `POST:${updated.id}`, memberKey], updated);
      queryClient.setQueryData(
        ['engagement-batch', 'POST', memberKey, postTargets.join(',')],
        (prev) => ({ ...(prev || {}), [String(updated.id)]: updated }),
      );
      queryClient.invalidateQueries({ queryKey: ['my-likes'] });
    },
  });

  const create = useMutation({
    mutationFn: () =>
      createBoard({
        categoryId: Number(form.categoryId),
        title: form.title.trim(),
        content: form.content.trim(),
      }),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['boards'] });
      setForm({ categoryId: 10, title: '', content: '' });
      setShowWrite(false);
    },
  });

  const engagementMap = engagementQuery.data || {};
  const visible = allPosts
    .filter((post) => {
      const q = search.trim().toLocaleLowerCase();
      if (!q) return true;
      return `${post.title} ${post.content || ''} ${post.authorName || ''} ${post.schoolName || ''}`.toLocaleLowerCase().includes(q);
    })
    .sort((a, b) => {
      if (sort === 'comments') return (b.commentCount ?? 0) - (a.commentCount ?? 0);
      if (sort === 'likes') {
        const la = engagementMap[String(a.postId)]?.likeCount ?? 0;
        const lb = engagementMap[String(b.postId)]?.likeCount ?? 0;
        return lb - la;
      }
      return 0;
    });

  function handleQuickLike(event, postId, currentlyLiked) {
    event.preventDefault();
    event.stopPropagation();
    if (!session?.authenticated) {
      navigate('/login?next=/community');
      return;
    }
    toggleLike.mutate({ id: postId, active: !currentlyLiked });
  }

  return (
    <div>
      <div className="page-heading">
        <div>
          <span className="eyebrow">CAMPUS COMMUNITY</span>
          <h1>캠퍼스 커뮤니티</h1>
          <p className="muted">같은 학교 이웃들과 학과 정보, 맛집 추천, 고민상담을 자유롭게 나눠 보세요.</p>
        </div>
        {session?.authenticated ? (
          <button type="button" className="button primary" onClick={() => setShowWrite((v) => !v)}>
            {showWrite ? '글쓰기 닫기' : '＋ 새 글 작성'}
          </button>
        ) : (
          <Link className="button primary" to="/login?next=/community">로그인 후 글쓰기</Link>
        )}
      </div>

      {showWrite && session?.authenticated && (
        <form className="panel stack-gap" style={{ marginBottom: 18 }} onSubmit={(e) => { e.preventDefault(); create.mutate(); }}>
          <h2>새 게시글 작성</h2>
          <fieldset disabled={create.isPending}>
            <div className="form-grid">
              <label className="field">
                카테고리
                <select value={form.categoryId} onChange={(e) => setForm({ ...form, categoryId: Number(e.target.value) })}>
                  {BOARD_CATEGORIES.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
                </select>
              </label>
              <label className="field">
                제목
                <input required maxLength={150} value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} placeholder="제목을 입력해 주세요" />
              </label>
            </div>
            <label className="field">
              내용
              <textarea required rows="5" maxLength={3000} value={form.content} onChange={(e) => setForm({ ...form, content: e.target.value })} placeholder="캠퍼스 이웃과 나누고 싶은 이야기를 적어 주세요." />
            </label>
            <div className="form-actions">
              <button className="button primary" type="submit">{create.isPending ? '등록 중…' : '게시글 등록'}</button>
              <button className="button" type="button" onClick={() => setShowWrite(false)}>취소</button>
            </div>
          </fieldset>
          {create.isError && <ErrorMessage error={create.error} />}
        </form>
      )}

      <div className="listing-controls">
        <label className="search-field">
          <span aria-hidden="true">⌕</span>
          <input type="search" value={search} onChange={(e) => setSearch(e.target.value)} placeholder="게시글 제목·내용·작성자 검색" />
        </label>
        <select aria-label="게시글 정렬" value={sort} onChange={(e) => setSort(e.target.value)}>
          <option value="latest">최신순</option>
          <option value="likes">좋아요순</option>
          <option value="comments">댓글 많은순</option>
        </select>
      </div>

      <div className="category-tabs">
        <button type="button" className={categoryId === null ? 'selected' : ''} onClick={() => setCategoryId(null)}>전체</button>
        {BOARD_CATEGORIES.map((c) => (
          <button key={c.id} type="button" className={categoryId === c.id ? 'selected' : ''} onClick={() => setCategoryId(c.id)}>
            {c.name}
          </button>
        ))}
      </div>

      {postsQuery.isPending ? <Loading /> : postsQuery.isError ? (
        <ErrorMessage error={postsQuery.error} retry={() => postsQuery.refetch()} />
      ) : visible.length === 0 ? (
        <div className="panel feedback">
          <h3>아직 게시글이 없어요</h3>
          <p className="muted">우리 학교 커뮤니티의 첫 이야기를 남겨 보세요.</p>
        </div>
      ) : (
        <div className="stack-list">
          {visible.map((post) => {
            const state = engagementMap[String(post.postId)] || { liked: false, likeCount: 0 };
            return (
              <Link className="panel board-row" key={post.postId} to={`/community/${post.postId}`}>
                <div className="card-header-row">
                  <div>
                    <div className="inline-meta">
                      <span className="badge">{post.categoryName || '게시판'}</span>
                      {post.schoolName && <span className="muted" style={{ fontSize: 12 }}>{post.schoolName}</span>}
                    </div>
                    <h3 style={{ margin: '10px 0 6px' }}>{post.title}</h3>
                    <p className="muted" style={{ marginBottom: 0 }}>
                      {(post.content || '').slice(0, 120)}{(post.content || '').length > 120 ? '…' : ''}
                    </p>
                  </div>
                  <div className="board-meta-right">
                    <span>{post.authorName || post.writer}</span>
                    <span>댓글 {post.commentCount ?? 0}</span>
                    <span>{formatDateTime(post.regtime)}</span>
                    <button
                      type="button"
                      className={`button small ${state.liked ? 'active-like' : ''}`}
                      aria-pressed={Boolean(state.liked)}
                      aria-label={`${post.title} 좋아요 (${state.likeCount ?? 0})`}
                      onClick={(e) => handleQuickLike(e, post.postId, state.liked)}
                    >
                      {state.liked ? '♥' : '♡'} {state.likeCount ?? 0}
                    </button>
                  </div>
                </div>
              </Link>
            );
          })}
        </div>
      )}
    </div>
  );
}

function PostDetail({ postId, session }) {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [editing, setEditing] = useState(false);
  const [editForm, setEditForm] = useState({ categoryId: 10, title: '', content: '' });
  const [commentText, setCommentText] = useState('');
  const [commentSort, setCommentSort] = useState('oldest');

  const postQuery = useQuery({
    queryKey: ['board', postId, session?.member?.id ?? 'guest'],
    queryFn: () => getBoard(postId),
  });
  const commentsQuery = useQuery({
    queryKey: ['board-comments', postId, session?.member?.id ?? 'guest'],
    queryFn: () => getComments(postId),
  });

  const saveEdit = useMutation({
    mutationFn: () => updateBoard(postId, {
      categoryId: Number(editForm.categoryId),
      title: editForm.title.trim(),
      content: editForm.content.trim(),
    }),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['board', postId] });
      await queryClient.invalidateQueries({ queryKey: ['boards'] });
      setEditing(false);
    },
  });

  const removePost = useMutation({
    mutationFn: () => deleteBoard(postId),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['boards'] });
      navigate('/community', { replace: true });
    },
  });

  const addComment = useMutation({
    mutationFn: () => createComment(postId, commentText.trim()),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['board-comments', postId] });
      await queryClient.invalidateQueries({ queryKey: ['boards'] });
      setCommentText('');
    },
  });

  const removeComment = useMutation({
    mutationFn: (commentId) => deleteComment(postId, commentId),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['board-comments', postId] });
      await queryClient.invalidateQueries({ queryKey: ['boards'] });
    },
  });

  if (postQuery.isPending) return <Loading />;
  if (postQuery.isError) return <ErrorMessage error={postQuery.error} retry={() => postQuery.refetch()} />;

  const post = postQuery.data;
  const rawComments = commentsQuery.data || [];
  const comments = commentSort === 'newest' ? [...rawComments].reverse() : rawComments;
  const isAuthor = Boolean(
    session?.authenticated
    && (post.authorMemberId != null
      ? Number(post.authorMemberId) === Number(session.member?.id)
      : Boolean(session.actorKey && post.writer === session.actorKey)),
  );

  function handleDeletePost() {
    if (!window.confirm('이 게시글을 삭제할까요? 삭제 후 복구할 수 없어요.')) return;
    removePost.mutate();
  }

  function handleDeleteComment(commentId) {
    if (!window.confirm('이 댓글을 삭제할까요?')) return;
    removeComment.mutate(commentId);
  }

  return (
    <div className="form-page stack-gap">
      <Link className="back-link" to="/community">← 커뮤니티 목록</Link>
      <article className="panel stack-gap">
        {!editing ? (
          <>
            <span className="badge">{post.categoryName || '게시판'}</span>
            <h1 style={{ marginTop: 12 }}>{post.title}</h1>
            <p className="muted">
              {post.authorName || post.writer}{post.schoolName ? ` · ${post.schoolName}` : ''} · {formatDateTime(post.regtime)}
            </p>
            <hr className="divider" />
            <p className="product-description">{post.content}</p>
            <div className="card-header-row" style={{ marginTop: 24 }}>
              <EngagementBar type="POST" id={post.postId} session={session} />
              {isAuthor && (
                <div className="form-actions" style={{ marginTop: 0 }}>
                  <button
                    type="button"
                    className="button small"
                    onClick={() => {
                      setEditForm({ categoryId: post.categoryId, title: post.title, content: post.content });
                      setEditing(true);
                    }}
                  >
                    수정
                  </button>
                  <button type="button" className="button small danger" disabled={removePost.isPending} onClick={handleDeletePost}>
                    삭제
                  </button>
                </div>
              )}
            </div>
            {removePost.isError && <ErrorMessage error={removePost.error} />}
          </>
        ) : (
          <form onSubmit={(e) => { e.preventDefault(); saveEdit.mutate(); }}>
            <h2>게시글 수정</h2>
            <label className="field">
              카테고리
              <select value={editForm.categoryId} onChange={(e) => setEditForm({ ...editForm, categoryId: Number(e.target.value) })}>
                {BOARD_CATEGORIES.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
              </select>
            </label>
            <label className="field">제목<input required maxLength={150} value={editForm.title} onChange={(e) => setEditForm({ ...editForm, title: e.target.value })} /></label>
            <label className="field">내용<textarea required rows="6" maxLength={3000} value={editForm.content} onChange={(e) => setEditForm({ ...editForm, content: e.target.value })} /></label>
            <div className="form-actions">
              <button className="button primary" type="submit" disabled={saveEdit.isPending}>수정 저장</button>
              <button className="button" type="button" onClick={() => setEditing(false)}>취소</button>
            </div>
            {saveEdit.isError && <ErrorMessage error={saveEdit.error} />}
          </form>
        )}
      </article>

      <section className="panel stack-gap">
        <div className="card-header-row">
          <h2 style={{ margin: 0 }}>댓글 ({comments.length})</h2>
          {comments.length > 1 && (
            <select aria-label="댓글 정렬" value={commentSort} onChange={(e) => setCommentSort(e.target.value)}>
              <option value="oldest">등록순</option>
              <option value="newest">최신순</option>
            </select>
          )}
        </div>
        {session?.authenticated ? (
          <form className="inline-form-row" onSubmit={(e) => { e.preventDefault(); if (commentText.trim()) addComment.mutate(); }}>
            <input
              value={commentText}
              onChange={(e) => setCommentText(e.target.value)}
              placeholder="따뜻한 댓글을 남겨 주세요"
              maxLength={1000}
              style={{ flex: 1 }}
            />
            <button className="button primary" type="submit" disabled={!commentText.trim() || addComment.isPending}>
              {addComment.isPending ? '등록 중…' : '댓글 등록'}
            </button>
          </form>
        ) : (
          <p className="muted"><Link className="text-link" to={`/login?next=/community/${postId}`}>로그인</Link> 후 댓글을 작성할 수 있어요.</p>
        )}
        {addComment.isError && <ErrorMessage error={addComment.error} />}

        <div className="stack-list" style={{ marginTop: 18 }}>
          {comments.map((c) => {
            const canDel = session?.authenticated && Number(c.memberId) === Number(session.member?.id);
            const isPostAuthor = post.authorMemberId != null && c.memberId != null && Number(c.memberId) === Number(post.authorMemberId);
            return (
              <div className="comment-item" key={c.commentId}>
                <div className="card-header-row">
                  <div className="inline-meta">
                    <strong>{c.authorName}{c.schoolName ? ` · ${c.schoolName}` : ''}</strong>
                    {isPostAuthor && <span className="badge student">작성자</span>}
                  </div>
                  <span className="muted">{formatDateTime(c.regtime)}</span>
                </div>
                <p className="product-description" style={{ margin: '8px 0 10px' }}>{c.content}</p>
                <div className="card-header-row">
                  <EngagementBar type="COMMENT" id={c.commentId} session={session} compact />
                  {canDel && (
                    <button type="button" className="button small danger" disabled={removeComment.isPending} onClick={() => handleDeleteComment(c.commentId)}>
                      삭제
                    </button>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      </section>
    </div>
  );
}
