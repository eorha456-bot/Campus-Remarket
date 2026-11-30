import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  approveShop,
  assignShopOwner,
  createAdminCategory,
  createAdminSchool,
  deleteAdminCategory,
  deleteAdminSchool,
  getAdminCategories,
  getAdminDashboard,
  getAdminHistory,
  getAdminSchools,
  updateAdminCategory,
  updateAdminSchool,
  uploadSchoolImage,
} from '../api/portal.js';
import { searchAddress } from '../api/shops.js';
import { ErrorMessage, Loading, RoleRequired } from '../components/Feedback.jsx';
import AdminCategoriesTab from './admin/AdminCategoriesTab.jsx';
import AdminHistoryTab from './admin/AdminHistoryTab.jsx';
import AdminOverviewTab from './admin/AdminOverviewTab.jsx';
import AdminSchoolsTab from './admin/AdminSchoolsTab.jsx';
import AdminShopsTab from './admin/AdminShopsTab.jsx';

const EMPTY_SCHOOL = {
  id: null,
  name: '',
  region: '',
  address: '',
  latitude: '',
  longitude: '',
  emailDomain: '',
  photo: '',
  mapImage: '',
  version: null,
};

function toNumberOrNull(value) {
  if (value === '' || value === null || value === undefined) return null;
  const num = Number(value);
  return Number.isFinite(num) ? num : null;
}

export default function AdminPortalPage({ session }) {
  const isAdmin = session?.authenticated && session?.member?.role === 'ADMIN';
  const queryClient = useQueryClient();

  const [tab, setTab] = useState('shops');
  const [subTab, setSubTab] = useState('members');
  const [shopFilter, setShopFilter] = useState('ALL');
  const [shopSearch, setShopSearch] = useState('');
  const [shopNotes, setShopNotes] = useState({});
  const [ownerChoices, setOwnerChoices] = useState({});
  const [memberRoleFilter, setMemberRoleFilter] = useState('ALL');
  const [memberSearch, setMemberSearch] = useState('');

  const [schoolForm, setSchoolForm] = useState(EMPTY_SCHOOL);
  const [geoNotice, setGeoNotice] = useState('');
  const [uploadError, setUploadError] = useState(null);
  const [uploadingField, setUploadingField] = useState('');
  const [newCategoryName, setNewCategoryName] = useState('');
  const [editingCategories, setEditingCategories] = useState({});
  const [notice, setNotice] = useState('');
  const [localError, setLocalError] = useState(null);

  const dashboardQuery = useQuery({
    queryKey: ['admin-dashboard'],
    queryFn: getAdminDashboard,
    enabled: Boolean(isAdmin),
  });

  const schoolsQuery = useQuery({
    queryKey: ['admin-schools'],
    queryFn: getAdminSchools,
    enabled: Boolean(isAdmin && tab === 'schools'),
  });

  const categoriesQuery = useQuery({
    queryKey: ['admin-categories'],
    queryFn: getAdminCategories,
    enabled: Boolean(isAdmin && tab === 'categories'),
  });

  const historyQuery = useQuery({
    queryKey: ['admin-history'],
    queryFn: getAdminHistory,
    enabled: Boolean(isAdmin && tab === 'history'),
  });

  async function refresh(message, keys = ['admin-dashboard', 'admin-history']) {
    if (message !== undefined) setNotice(message);
    for (const key of keys) {
      await queryClient.invalidateQueries({ queryKey: [key] });
    }
  }

  const approvalMutation = useMutation({
    mutationFn: ({ shop, approved }) =>
      approveShop(shop.id, {
        approved,
        version: shop.version,
        note: (shopNotes[shop.id] || '').trim(),
      }),
    onSuccess: (_, { shop, approved }) => {
      setShopNotes((prev) => ({ ...prev, [shop.id]: '' }));
      return refresh(approved ? '가게를 학생 화면에 공개 승인했어요.' : '가게를 비공개(공개 해제)로 변경했어요.');
    },
  });

  const assignMutation = useMutation({
    mutationFn: ({ shop, ownerId }) =>
      assignShopOwner(shop.id, {
        ownerId: ownerId ? Number(ownerId) : null,
        version: shop.version,
        note: (shopNotes[shop.id] || '').trim(),
      }),
    onSuccess: (_, { shop }) => {
      setShopNotes((prev) => ({ ...prev, [shop.id]: '' }));
      setOwnerChoices((prev) => {
        const next = { ...prev };
        delete next[shop.id];
        return next;
      });
      return refresh('담당 사장님 배정을 변경했어요.');
    },
  });

  const saveSchoolMutation = useMutation({
    mutationFn: () => {
      const payload = {
        name: schoolForm.name.trim(),
        region: schoolForm.region.trim(),
        address: schoolForm.address.trim(),
        latitude: toNumberOrNull(schoolForm.latitude),
        longitude: toNumberOrNull(schoolForm.longitude),
        emailDomain: schoolForm.emailDomain.trim(),
        photo: schoolForm.photo,
        mapImage: schoolForm.mapImage,
        version: schoolForm.version,
      };
      return schoolForm.id
        ? updateAdminSchool(schoolForm.id, payload)
        : createAdminSchool(payload);
    },
    onSuccess: () => {
      setSchoolForm(EMPTY_SCHOOL);
      setGeoNotice('');
      setUploadError(null);
      return refresh('학교 정보를 저장했어요.', ['admin-schools', 'admin-dashboard', 'schools']);
    },
  });

  const deleteSchoolMutation = useMutation({
    mutationFn: ({ id, version }) => deleteAdminSchool(id, version),
    onSuccess: () => refresh('학교를 삭제했어요.', ['admin-schools', 'admin-dashboard', 'schools']),
  });

  const createCategoryMutation = useMutation({
    mutationFn: () => createAdminCategory({ name: newCategoryName.trim() }),
    onSuccess: () => {
      setNewCategoryName('');
      return refresh('업종 분류를 추가했어요.', ['admin-categories', 'business-categories', 'admin-dashboard']);
    },
  });

  const updateCategoryMutation = useMutation({
    mutationFn: ({ id, name, version }) => updateAdminCategory(id, { name, version }),
    onSuccess: (_, { id }) => {
      setEditingCategories((prev) => {
        const next = { ...prev };
        delete next[id];
        return next;
      });
      return refresh('업종 이름을 수정했어요.', ['admin-categories', 'business-categories', 'admin-dashboard']);
    },
  });

  const deleteCategoryMutation = useMutation({
    mutationFn: ({ id, version }) => deleteAdminCategory(id, version),
    onSuccess: () => refresh('업종 분류를 삭제했어요.', ['admin-categories', 'business-categories', 'admin-dashboard']),
  });

  async function handleSchoolAddressSearch() {
    setGeoNotice('');
    if (!schoolForm.address.trim()) {
      setGeoNotice('검색할 학교 주소를 입력해 주세요.');
      return;
    }
    try {
      const result = await searchAddress(schoolForm.address.trim());
      setGeoNotice(result.message || '');
      if (result.found && result.point) {
        setSchoolForm((prev) => ({
          ...prev,
          latitude: result.point.latitude ?? '',
          longitude: result.point.longitude ?? '',
        }));
      }
    } catch (error) {
      setGeoNotice(error.message || '주소를 찾지 못했어요.');
    }
  }

  async function handleImageUpload(field, file) {
    if (!file) return;
    setUploadingField(field);
    setUploadError(null);
    setNotice('');
    try {
      const uploaded = await uploadSchoolImage(file);
      if (uploaded?.name) {
        setSchoolForm((prev) => ({ ...prev, [field]: uploaded.name }));
        setNotice(`이미지를 업로드했어요 (${uploaded.name}). 아래 "학교 저장"을 눌러 반영해 주세요.`);
      }
    } catch (error) {
      setUploadError(error);
    } finally {
      setUploadingField('');
    }
  }

  function handleApprovalToggle(shop) {
    setLocalError(null);
    setNotice('');
    if (shop.approved) {
      const note = (shopNotes[shop.id] || '').trim();
      if (!note) {
        setLocalError({ message: `"${shop.name}" 공개를 해제하려면 사유 메모를 반드시 입력해 주세요.` });
        return;
      }
      if (!window.confirm(`"${shop.name}"의 학생 화면 공개를 해제할까요?\n사유: ${note}`)) return;
    }
    approvalMutation.mutate({ shop, approved: !shop.approved });
  }

  if (!isAdmin) {
    return (
      <RoleRequired
        session={session}
        roles={['ADMIN']}
        title="관리자 전용 페이지예요"
        description="전체 회원·가게 승인·학교 및 업종 카탈로그 관리는 관리자 계정으로 로그인한 뒤 이용할 수 있어요."
      />
    );
  }

  if (dashboardQuery.isPending) return <Loading />;
  if (dashboardQuery.isError) {
    return <ErrorMessage error={dashboardQuery.error} retry={() => dashboardQuery.refetch()} />;
  }

  const data = dashboardQuery.data;
  const counts = data.counts || {};
  const members = data.members || [];
  const owners = members.filter((m) => m.role === 'OWNER');
  const shops = data.shops || [];
  const trades = data.trades || [];
  const ratings = data.ratings || [];
  const ratingSummary = data.ratingSummary || {};
  const days = data.days || [];
  const maxDayCount = Math.max(1, ...days.map((d) => Number(d.count) || 0));

  const activeError =
    localError ||
    uploadError ||
    approvalMutation.error ||
    assignMutation.error ||
    saveSchoolMutation.error ||
    deleteSchoolMutation.error ||
    createCategoryMutation.error ||
    updateCategoryMutation.error ||
    deleteCategoryMutation.error;

  return (
    <section className="stack-gap">
      <div className="page-heading">
        <div>
          <p className="eyebrow">ADMIN PORTAL</p>
          <h1>관리자 센터</h1>
          <p className="muted">캠퍼스 리마켓 전체 현황, 가게 승인, 학교·업종 카탈로그를 한곳에서 관리해요.</p>
        </div>
        <button
          type="button"
          className="button small"
          disabled={dashboardQuery.isFetching}
          onClick={() => refresh('최신 현황을 불러왔어요.', ['admin-dashboard', 'admin-schools', 'admin-categories', 'admin-history'])}
        >
          {dashboardQuery.isFetching ? '새로고침 중…' : '↻ 새로고침'}
        </button>
      </div>

      {notice && <p className="success-message" role="status">{notice}</p>}
      {activeError && <ErrorMessage error={activeError} />}

      <div className="stat-grid">
        <div className="stat-card"><span>전체 회원</span><strong>{counts.members ?? 0}</strong></div>
        <div className="stat-card"><span>학생 회원</span><strong>{counts.students ?? 0}</strong></div>
        <div className="stat-card"><span>전체 가게</span><strong>{counts.shops ?? 0}</strong></div>
        <div className="stat-card"><span>승인 대기 가게</span><strong>{counts.pendingShops ?? 0}</strong></div>
        <div className="stat-card"><span>등록 상품</span><strong>{counts.sales ?? 0}</strong></div>
        <div className="stat-card"><span>전체 거래</span><strong>{counts.trades ?? 0}</strong></div>
        <div className="stat-card"><span>완료 거래</span><strong>{counts.completed ?? 0}</strong></div>
        <div className="stat-card"><span>거래 평가</span><strong>{counts.ratings ?? 0}</strong></div>
      </div>

      <div className="detail-layout">
        <section className="panel">
          <h3>최근 7일 거래 추이</h3>
          <div className="bar-chart" aria-label="최근 7일 거래 건수">
            {days.map((d) => {
              const pct = Math.round(((Number(d.count) || 0) / maxDayCount) * 100);
              return (
                <div key={d.day} className="bar-col">
                  <span className="muted">{d.count}</span>
                  <div className="bar-track">
                    <div className="bar-fill" style={{ height: `${Math.max(pct, d.count > 0 ? 12 : 3)}%` }} />
                  </div>
                  <small>{String(d.day).slice(5)}</small>
                </div>
              );
            })}
          </div>
        </section>

        <section className="panel">
          <h3>매너 평가 요약</h3>
          <dl className="product-facts compact-facts">
            <div><dt>전체 평가</dt><dd>{ratingSummary.total ?? 0}건</dd></div>
            <div><dt>긍정 평가</dt><dd>{ratingSummary.good ?? 0}건</dd></div>
            <div><dt>중립 평가</dt><dd>{ratingSummary.neutral ?? 0}건</dd></div>
            <div><dt>부정 평가</dt><dd>{ratingSummary.bad ?? 0}건</dd></div>
            <div><dt>별점 후기</dt><dd>{ratingSummary.stars ?? 0}건</dd></div>
          </dl>
        </section>
      </div>

      <div className="tab-strip" role="tablist">
        <button type="button" role="tab" aria-selected={tab === 'shops'} className={tab === 'shops' ? 'selected' : ''} onClick={() => setTab('shops')}>
          가게 승인·배정 ({shops.length})
        </button>
        <button type="button" role="tab" aria-selected={tab === 'overview'} className={tab === 'overview' ? 'selected' : ''} onClick={() => setTab('overview')}>
          회원·거래·후기
        </button>
        <button type="button" role="tab" aria-selected={tab === 'schools'} className={tab === 'schools' ? 'selected' : ''} onClick={() => setTab('schools')}>
          학교 관리
        </button>
        <button type="button" role="tab" aria-selected={tab === 'categories'} className={tab === 'categories' ? 'selected' : ''} onClick={() => setTab('categories')}>
          업종 관리
        </button>
        <button type="button" role="tab" aria-selected={tab === 'history'} className={tab === 'history' ? 'selected' : ''} onClick={() => setTab('history')}>
          관리자 이력
        </button>
      </div>

      {tab === 'shops' && (
        <AdminShopsTab
          shops={shops}
          owners={owners}
          shopFilter={shopFilter}
          setShopFilter={setShopFilter}
          shopSearch={shopSearch}
          setShopSearch={setShopSearch}
          shopNotes={shopNotes}
          setShopNotes={setShopNotes}
          ownerChoices={ownerChoices}
          setOwnerChoices={setOwnerChoices}
          onToggleApproval={handleApprovalToggle}
          onAssignOwner={(shop, ownerId) => {
            setLocalError(null);
            setNotice('');
            assignMutation.mutate({ shop, ownerId });
          }}
          isApproving={approvalMutation.isPending}
          isAssigning={assignMutation.isPending}
        />
      )}

      {tab === 'overview' && (
        <AdminOverviewTab
          subTab={subTab}
          setSubTab={setSubTab}
          members={members}
          trades={trades}
          ratings={ratings}
          memberRoleFilter={memberRoleFilter}
          setMemberRoleFilter={setMemberRoleFilter}
          memberSearch={memberSearch}
          setMemberSearch={setMemberSearch}
        />
      )}

      {tab === 'schools' && (
        <AdminSchoolsTab
          schoolForm={schoolForm}
          setSchoolForm={setSchoolForm}
          emptySchool={EMPTY_SCHOOL}
          geoNotice={geoNotice}
          uploadingField={uploadingField}
          schoolsQuery={schoolsQuery}
          onSearchAddress={handleSchoolAddressSearch}
          onUploadImage={handleImageUpload}
          onSaveSchool={(event) => {
            event.preventDefault();
            setNotice('');
            setUploadError(null);
            saveSchoolMutation.mutate();
          }}
          onDeleteSchool={(payload) => deleteSchoolMutation.mutate(payload)}
          isSaving={saveSchoolMutation.isPending}
          isDeleting={deleteSchoolMutation.isPending}
        />
      )}

      {tab === 'categories' && (
        <AdminCategoriesTab
          newCategoryName={newCategoryName}
          setNewCategoryName={setNewCategoryName}
          editingCategories={editingCategories}
          setEditingCategories={setEditingCategories}
          categoriesQuery={categoriesQuery}
          onCreateCategory={(event) => {
            event.preventDefault();
            if (!newCategoryName.trim()) return;
            setNotice('');
            createCategoryMutation.mutate();
          }}
          onUpdateCategory={(payload) => updateCategoryMutation.mutate(payload)}
          onDeleteCategory={(payload) => deleteCategoryMutation.mutate(payload)}
          isCreating={createCategoryMutation.isPending}
          isUpdating={updateCategoryMutation.isPending}
          isDeleting={deleteCategoryMutation.isPending}
        />
      )}

      {tab === 'history' && <AdminHistoryTab historyQuery={historyQuery} />}
    </section>
  );
}
