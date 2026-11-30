import { SHOP_STATUSES } from '../../api/portal.js';

export default function OwnerOpsTab({ opsForm, setOpsForm, onSubmit, isPending }) {
  return (
    <section className="panel">
      <h2>운영 정보 수정</h2>
      <p className="muted">사장님과 매니저 모두 영업시간·메뉴·휴무일·이벤트·여유 공간을 수정할 수 있어요.</p>
      <form onSubmit={onSubmit}>
        <div className="form-grid">
          <label className="field">
            영업시간 *
            <input
              required
              maxLength={100}
              value={opsForm.busitime}
              onChange={(e) => setOpsForm({ ...opsForm, busitime: e.target.value })}
            />
          </label>
          <label className="field">
            영업 상태 *
            <select
              value={opsForm.status}
              onChange={(e) => setOpsForm({ ...opsForm, status: e.target.value })}
            >
              {SHOP_STATUSES.map((status) => (
                <option key={status} value={status}>{status}</option>
              ))}
            </select>
          </label>
          <label className="field">
            가게 전화번호
            <input
              maxLength={50}
              value={opsForm.shopphone}
              onChange={(e) => setOpsForm({ ...opsForm, shopphone: e.target.value })}
            />
          </label>
          <label className="field">
            휴무일
            <input
              maxLength={20}
              value={opsForm.offday}
              onChange={(e) => setOpsForm({ ...opsForm, offday: e.target.value })}
            />
          </label>
          <label className="field">
            예약 안내
            <input
              maxLength={100}
              value={opsForm.reservtime}
              onChange={(e) => setOpsForm({ ...opsForm, reservtime: e.target.value })}
            />
          </label>
          <label className="field">
            여유 공간
            <input
              maxLength={50}
              value={opsForm.availablespace}
              onChange={(e) => setOpsForm({ ...opsForm, availablespace: e.target.value })}
            />
          </label>
        </div>
        <label className="field">
          진행 중 이벤트
          <input
            maxLength={50}
            value={opsForm.specialevent}
            onChange={(e) => setOpsForm({ ...opsForm, specialevent: e.target.value })}
          />
        </label>
        <label className="field">
          대표 메뉴
          <textarea
            rows={4}
            maxLength={400}
            value={opsForm.bmenu}
            onChange={(e) => setOpsForm({ ...opsForm, bmenu: e.target.value })}
          />
        </label>
        <div className="form-actions">
          <button type="submit" className="button primary" disabled={isPending}>
            {isPending ? '저장 중…' : '운영 정보 저장'}
          </button>
        </div>
      </form>
    </section>
  );
}
