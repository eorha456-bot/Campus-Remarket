import { ErrorMessage, Loading, formatDateTime, roleLabel } from '../../components/Feedback.jsx';

export default function OwnerHistoryTab({ historyQuery }) {
  return (
    <section className="panel">
      <h2>가게 정보 변경 이력</h2>
      {historyQuery.isPending ? (
        <Loading />
      ) : historyQuery.isError ? (
        <ErrorMessage error={historyQuery.error} retry={() => historyQuery.refetch()} />
      ) : (historyQuery.data || []).length === 0 ? (
        <p className="muted">아직 기록된 변경 이력이 없어요.</p>
      ) : (
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>일시</th>
                <th>변경자</th>
                <th>항목</th>
                <th>이전 값</th>
                <th>변경 값</th>
              </tr>
            </thead>
            <tbody>
              {historyQuery.data.map((row) => (
                <tr key={row.changeId}>
                  <td>{formatDateTime(row.changedAt)}</td>
                  <td>{row.actorName} ({roleLabel(row.actorRole)})</td>
                  <td>{row.fieldLabel}</td>
                  <td>{row.beforeValue || '(미입력)'}</td>
                  <td>{row.afterValue || '(미입력)'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
