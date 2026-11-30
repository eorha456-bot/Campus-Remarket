import { ErrorMessage, Loading } from '../../components/Feedback.jsx';

export default function AdminCategoriesTab({
  newCategoryName,
  setNewCategoryName,
  editingCategories,
  setEditingCategories,
  categoriesQuery,
  onCreateCategory,
  onUpdateCategory,
  onDeleteCategory,
  isCreating,
  isUpdating,
  isDeleting,
}) {
  return (
    <section className="panel stack-gap">
      <h2>가게 업종 분류 관리</h2>
      <form className="inline-form-row" onSubmit={onCreateCategory}>
        <input
          required
          maxLength={50}
          value={newCategoryName}
          onChange={(e) => setNewCategoryName(e.target.value)}
          placeholder="새 업종 이름 입력 (예: 스터디카페)"
        />
        <button type="submit" className="button primary small" disabled={isCreating}>
          업종 추가
        </button>
      </form>

      {categoriesQuery.isPending ? (
        <Loading />
      ) : categoriesQuery.isError ? (
        <ErrorMessage error={categoriesQuery.error} retry={() => categoriesQuery.refetch()} />
      ) : (
        <div className="stack-list">
          {(categoriesQuery.data || []).map((cat) => {
            const value = editingCategories[cat.id] ?? cat.name;
            return (
              <div key={cat.id} className="inline-form-row panel-row">
                <input
                  maxLength={50}
                  value={value}
                  onChange={(e) => setEditingCategories({ ...editingCategories, [cat.id]: e.target.value })}
                  aria-label={`${cat.name} 업종 이름`}
                />
                <span className="muted">가게 {cat.shops ?? 0}곳</span>
                <button
                  type="button"
                  className="button small"
                  disabled={isUpdating || !value.trim() || value.trim() === cat.name}
                  onClick={() =>
                    onUpdateCategory({
                      id: cat.id,
                      name: value.trim(),
                      version: cat.version,
                    })
                  }
                >
                  이름 변경
                </button>
                <button
                  type="button"
                  className="button small danger"
                  disabled={isDeleting}
                  onClick={() => {
                    if (window.confirm(`"${cat.name}" 업종을 삭제할까요?`)) {
                      onDeleteCategory({ id: cat.id, version: cat.version });
                    }
                  }}
                >
                  삭제
                </button>
              </div>
            );
          })}
        </div>
      )}
    </section>
  );
}
