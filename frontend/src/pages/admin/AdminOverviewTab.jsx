import {
  formatDateTime,
  formatTempDelta,
  roleLabel,
  sentimentLabel,
  studentStatusLabel,
  tradeStatusLabel,
} from '../../components/Feedback.jsx';

export default function AdminOverviewTab({
  subTab,
  setSubTab,
  members,
  trades,
  ratings,
  memberRoleFilter,
  setMemberRoleFilter,
  memberSearch,
  setMemberSearch,
}) {
  const filteredMembers = members.filter((m) => {
    if (memberRoleFilter !== 'ALL' && m.role !== memberRoleFilter) return false;
    const q = memberSearch.trim().toLowerCase();
    if (!q) return true;
    return `${m.name || ''} ${m.loginId || ''} ${m.email || ''} ${m.phone || ''} ${m.businessNo || ''} ${m.schoolName || ''}`
      .toLowerCase()
      .includes(q);
  });

  return (
    <section className="panel stack-gap">
      <div className="tab-strip" role="tablist">
        <button type="button" role="tab" aria-selected={subTab === 'members'} className={subTab === 'members' ? 'selected' : ''} onClick={() => setSubTab('members')}>
          회원 ({members.length})
        </button>
        <button type="button" role="tab" aria-selected={subTab === 'trades'} className={subTab === 'trades' ? 'selected' : ''} onClick={() => setSubTab('trades')}>
          거래 ({trades.length})
        </button>
        <button type="button" role="tab" aria-selected={subTab === 'ratings'} className={subTab === 'ratings' ? 'selected' : ''} onClick={() => setSubTab('ratings')}>
          매너 평가 ({ratings.length})
        </button>
      </div>

      {subTab === 'members' && (
        <>
          <div className="listing-controls" style={{ marginBottom: 10 }}>
            <label className="search-field">
              <span aria-hidden="true">⌕</span>
              <input
                type="search"
                value={memberSearch}
                onChange={(e) => setMemberSearch(e.target.value)}
                placeholder="이름, 아이디, 이메일, 연락처, 사업자번호, 학교 검색"
              />
            </label>
          </div>
          <div className="role-pills">
            {['ALL', 'STUDENT', 'OWNER', 'MANAGER', 'ADMIN'].map((r) => (
              <button
                key={r}
                type="button"
                className={memberRoleFilter === r ? 'selected' : ''}
                aria-pressed={memberRoleFilter === r}
                onClick={() => setMemberRoleFilter(r)}
              >
                {r === 'ALL' ? '전체' : roleLabel(r)}
              </button>
            ))}
          </div>
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>ID</th>
                  <th>역할</th>
                  <th>이름</th>
                  <th>아이디</th>
                  <th>학교</th>
                  <th>연락처 / 사업자번호</th>
                  <th>이메일 / 상태</th>
                </tr>
              </thead>
              <tbody>
                {filteredMembers.map((m) => (
                  <tr key={m.id}>
                    <td>{m.id}</td>
                    <td><span className="badge">{roleLabel(m.role)}</span></td>
                    <td>{m.name}</td>
                    <td>{m.loginId}</td>
                    <td>{m.schoolName || '-'}</td>
                    <td>{[m.phone, m.businessNo].filter(Boolean).join(' · ') || '-'}</td>
                    <td>
                      {m.email || '-'}
                      {m.studentStatus ? ` (${studentStatusLabel(m.studentStatus)})` : ''}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </>
      )}

      {subTab === 'trades' && (
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>주문번호</th>
                <th>상품</th>
                <th>구매자 / 판매자</th>
                <th>금액</th>
                <th>상태</th>
                <th>만날 장소·시간</th>
                <th>생성일</th>
              </tr>
            </thead>
            <tbody>
              {trades.map((t) => (
                <tr key={t.id}>
                  <td>{t.id}</td>
                  <td>{t.product}</td>
                  <td>{t.buyer || '-'} → {t.seller || '-'}</td>
                  <td>{Number(t.amount || 0) === 0 ? '무료 나눔' : `${Number(t.amount).toLocaleString('ko-KR')}원`}</td>
                  <td><span className="badge">{tradeStatusLabel(t.status)}</span></td>
                  <td>{t.meetingPlace || '-'} {t.meetingTime ? `(${formatDateTime(t.meetingTime)})` : ''}</td>
                  <td>{formatDateTime(t.createdAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {subTab === 'ratings' && (
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>일시</th>
                <th>주문번호</th>
                <th>평가자 → 대상</th>
                <th>성향 / 별점</th>
                <th>내용</th>
                <th>온도 변화</th>
              </tr>
            </thead>
            <tbody>
              {ratings.map((r, index) => (
                <tr key={`${r.orderId}-${index}`}>
                  <td>{formatDateTime(r.createdAt)}</td>
                  <td>{r.orderId}</td>
                  <td>{r.reviewer || '-'} → {r.recipient || '-'}</td>
                  <td>
                    <span className={`badge ${r.sentiment === 'BAD' ? 'student' : ''}`}>
                      {sentimentLabel(r.sentiment)}{r.score ? ` · ★${r.score}` : ''}
                    </span>
                  </td>
                  <td>{[r.attitude, r.content || r.feedback].filter(Boolean).join(' · ') || '-'}</td>
                  <td>{formatTempDelta(r.delta)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
