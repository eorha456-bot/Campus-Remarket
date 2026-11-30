export default function OwnerManagersTab({
  managers,
  maxManagers,
  managerForm,
  setManagerForm,
  onAddManager,
  onDeleteManager,
  isAdding,
  isDeleting,
}) {
  const managerLimitReached = managers.length >= maxManagers;

  return (
    <div className="stack-gap">
      <section className="panel">
        <h2>매니저 계정 추가 ({managers.length} / {maxManagers})</h2>
        <p className="muted">
          매니저는 최대 {maxManagers}명까지 등록할 수 있으며, 영업 상태와 운영 정보(메뉴·영업시간·휴무일 등)를 대신 관리할 수 있어요.
        </p>
        {managerLimitReached && (
          <p className="info-box" style={{ marginBottom: 14 }}>
            최대 매니저 수({maxManagers}명)에 도달했어요. 새 매니저를 추가하려면 기존 매니저를 먼저 삭제해 주세요.
          </p>
        )}
        <form
          onSubmit={(event) => {
            event.preventDefault();
            if (managerLimitReached) return;
            onAddManager();
          }}
        >
          <fieldset disabled={managerLimitReached || isAdding}>
            <div className="form-grid">
              <label className="field">
                이름 * (2~20자)
                <input
                  required
                  minLength={2}
                  maxLength={20}
                  value={managerForm.name}
                  onChange={(e) => setManagerForm({ ...managerForm, name: e.target.value })}
                />
              </label>
              <label className="field">
                로그인 아이디 * (영문 소문자·숫자·_ 4~20자)
                <input
                  required
                  minLength={4}
                  maxLength={20}
                  pattern="[a-z0-9_]{4,20}"
                  title="영문 소문자, 숫자, 밑줄(_) 4~20자로 입력해 주세요."
                  value={managerForm.loginId}
                  onChange={(e) => setManagerForm({ ...managerForm, loginId: e.target.value })}
                  placeholder="예: manager2"
                />
              </label>
            </div>
            <label className="field">
              초기 비밀번호 *
              <input
                required
                type="password"
                minLength={8}
                maxLength={64}
                value={managerForm.password}
                onChange={(e) => setManagerForm({ ...managerForm, password: e.target.value })}
                placeholder="영문·숫자 포함 8자 이상"
              />
            </label>
            <div className="form-actions">
              <button type="submit" className="button primary">
                {isAdding ? '추가 중…' : '매니저 추가'}
              </button>
            </div>
          </fieldset>
        </form>
      </section>

      <section className="panel">
        <h2>등록된 매니저 목록 ({managers.length} / {maxManagers})</h2>
        {managers.length === 0 ? (
          <p className="muted">등록된 매니저가 없어요.</p>
        ) : (
          <div className="stack-list">
            {managers.map((mgr) => (
              <div key={mgr.id} className="card-header-row panel-row">
                <div>
                  <strong>{mgr.name}</strong>
                  <p className="muted" style={{ marginBottom: 0 }}>아이디: {mgr.loginId}</p>
                </div>
                <button
                  type="button"
                  className="button small danger"
                  disabled={isDeleting}
                  onClick={() => {
                    if (window.confirm(`${mgr.name} 매니저 계정을 삭제할까요?`)) {
                      onDeleteManager(mgr.id);
                    }
                  }}
                >
                  삭제
                </button>
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
}
