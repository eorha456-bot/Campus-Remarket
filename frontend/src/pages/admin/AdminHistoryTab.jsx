import { adminActionLabel, ErrorMessage, formatDateTime, Loading } from '../../components/Feedback.jsx';

export default function AdminHistoryTab({ historyQuery }) {
  return (
    <section className="panel">
      <h2>관리자 작업 이력</h2>
      {historyQuery.isPending ? (
        <Loading />
      ) : historyQuery.isError ? (
        <ErrorMessage error={historyQuery.error} retry={() => historyQuery.refetch()} />
      ) : (historyQuery.data || []).length === 0 ? (
        <p className="muted">기록된 관리자 이력이 없어요.</p>
      ) : (
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>일시</th>
                <th>가게</th>
                <th>관리자</th>
                <th>작업</th>
                <th>변경 내용</th>
                <th>메모</th>
              </tr>
            </thead>
            <tbody>
              {historyQuery.data.map((row) => (
                <tr key={row.actionId}>
                  <td>{formatDateTime(row.createdAt)}</td>
                  <td>{row.shopId ? `#${row.shopId} ` : ''}{row.shopName || '-'}</td>
                  <td>{row.actorName || '-'}</td>
                  <td><span className="badge">{adminActionLabel(row.action)}</span></td>
                  <td>{row.beforeValue || '-'} → {row.afterValue || '-'}</td>
                  <td>{row.note || '-'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
