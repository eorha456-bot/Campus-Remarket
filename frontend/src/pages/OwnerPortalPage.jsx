import { useEffect, useRef, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { addManager, deleteManager } from '../api/auth.js';
import {
  SHOP_STATUSES,
  createOwnerShop,
  getOwnerDashboard,
  getOwnerHistory,
  saveOwnerLocation,
  updateOwnerOperations,
  updateOwnerShop,
  updateOwnerStatus,
} from '../api/portal.js';
import { getBusinessCategories, searchAddress } from '../api/shops.js';
import { ErrorMessage, Loading, RoleRequired, formatDateTime, roleLabel } from '../components/Feedback.jsx';
import ProductImage, { resolveShopPhotoUrl } from '../components/ProductImage.jsx';
import OwnerBasicLocationTab from './owner/OwnerBasicLocationTab.jsx';
import OwnerCreateShopForm from './owner/OwnerCreateShopForm.jsx';
import OwnerHistoryTab from './owner/OwnerHistoryTab.jsx';
import OwnerManagersTab from './owner/OwnerManagersTab.jsx';
import OwnerOpsTab from './owner/OwnerOpsTab.jsx';
import ShopReviewSection from '../components/ShopReviewSection.jsx';

const MAX_MANAGERS = 3;

function toNumberOrNull(value) {
  if (value === '' || value === null || value === undefined) return null;
  const num = Number(value);
  return Number.isFinite(num) ? num : null;
}

function emptyCreateForm(defaultCategory = '') {
  return {
    shopname: '',
    shopphone: '',
    busiKind: defaultCategory,
    bmenu: '',
    reservtime: '',
    busitime: '',
    offday: '',
    specialevent: '',
    sizeandtype: '',
    status: '영업종료',
    availablespace: '',
    address: '',
    latitude: '',
    longitude: '',
  };
}

function shopToOpsForm(shop) {
  return {
    shopphone: shop.phone || '',
    bmenu: shop.menu || '',
    reservtime: shop.reservation || '',
    busitime: shop.hours || '',
    offday: shop.offday || '',
    specialevent: shop.event || '',
    status: shop.status || '영업종료',
    availablespace: shop.space || '',
  };
}

function shopToBasicForm(shop) {
  return {
    shopname: shop.name || '',
    busiKind: shop.category || '',
    sizeandtype: shop.spaceType || '',
  };
}

function shopToPayloadBase(shop) {
  return {
    shopname: shop.name || '',
    shopphone: shop.phone || '',
    busiKind: shop.category || '',
    bmenu: shop.menu || '',
    reservtime: shop.reservation || '',
    busitime: shop.hours || '',
    offday: shop.offday || '',
    specialevent: shop.event || '',
    sizeandtype: shop.spaceType || '',
    status: shop.status || '영업종료',
    availablespace: shop.space || '',
    version: shop.version ?? null,
    address: shop.address || '',
    latitude: toNumberOrNull(shop.latitude),
    longitude: toNumberOrNull(shop.longitude),
  };
}

function buildCreatePayload(form) {
  return {
    shopname: form.shopname,
    shopphone: form.shopphone,
    busiKind: form.busiKind,
    bmenu: form.bmenu,
    reservtime: form.reservtime,
    busitime: form.busitime,
    offday: form.offday,
    specialevent: form.specialevent,
    sizeandtype: form.sizeandtype,
    status: form.status,
    availablespace: form.availablespace,
    version: null,
    address: form.address,
    latitude: toNumberOrNull(form.latitude),
    longitude: toNumberOrNull(form.longitude),
  };
}

export default function OwnerPortalPage({ session }) {
  const role = session?.member?.role;
  const isStaff = session?.authenticated && (role === 'OWNER' || role === 'MANAGER');
  const isOwner = session?.authenticated && role === 'OWNER';
  const queryClient = useQueryClient();

  const [tab, setTab] = useState('ops');
  const [createForm, setCreateForm] = useState(() => emptyCreateForm());
  const [opsForm, setOpsForm] = useState(() => shopToOpsForm({}));
  const [basicForm, setBasicForm] = useState(() => shopToBasicForm({}));
  const [locationForm, setLocationForm] = useState({ address: '', latitude: '', longitude: '' });
  const [managerForm, setManagerForm] = useState({ name: '', loginId: '', password: '' });
  const [notice, setNotice] = useState('');
  const [geoNotice, setGeoNotice] = useState('');
  const syncedKeyRef = useRef('');

  const dashboardQuery = useQuery({
    queryKey: ['owner-dashboard', session?.member?.id],
    queryFn: getOwnerDashboard,
    enabled: Boolean(isStaff),
  });

  const categoriesQuery = useQuery({
    queryKey: ['business-categories'],
    queryFn: getBusinessCategories,
    enabled: Boolean(isStaff),
  });

  const shop = dashboardQuery.data?.shop || null;

  const historyQuery = useQuery({
    queryKey: ['owner-history', shop?.id],
    queryFn: getOwnerHistory,
    enabled: Boolean(isStaff && shop && tab === 'history'),
  });

  useEffect(() => {
    if (shop) {
      const nextKey = `${shop.id}:${shop.version ?? ''}`;
      if (syncedKeyRef.current !== nextKey) {
        syncedKeyRef.current = nextKey;
        setOpsForm(shopToOpsForm(shop));
        setBasicForm(shopToBasicForm(shop));
        setLocationForm({
          address: shop.address || '',
          latitude: shop.latitude ?? '',
          longitude: shop.longitude ?? '',
        });
      }
    } else if (categoriesQuery.data?.length) {
      setCreateForm((prev) => (prev.busiKind ? prev : { ...prev, busiKind: categoriesQuery.data[0].name }));
    }
  }, [shop, categoriesQuery.data]);

  async function refreshAll(message) {
    if (message !== undefined) setNotice(message);
    await queryClient.invalidateQueries({ queryKey: ['owner-dashboard'] });
    await queryClient.invalidateQueries({ queryKey: ['owner-history'] });
  }

  const createMutation = useMutation({
    mutationFn: () => createOwnerShop(buildCreatePayload(createForm)),
    onSuccess: () => refreshAll('가게를 등록했어요. 관리자 승인 후 학생 화면에 공개돼요.'),
  });

  const opsMutation = useMutation({
    mutationFn: () => updateOwnerOperations({ ...shopToPayloadBase(shop), ...opsForm, version: shop?.version }),
    onSuccess: () => refreshAll('운영 정보를 저장했어요.'),
  });

  const basicMutation = useMutation({
    mutationFn: () => updateOwnerShop({ ...shopToPayloadBase(shop), ...basicForm, version: shop?.version }),
    onSuccess: () => refreshAll('가게 기본 정보를 저장했어요.'),
  });

  const statusMutation = useMutation({
    mutationFn: (nextStatus) => updateOwnerStatus(nextStatus, shop?.version),
    onSuccess: (_, nextStatus) => refreshAll(`영업 상태를 "${nextStatus}"(으)로 바꿨어요.`),
  });

  const locationMutation = useMutation({
    mutationFn: () =>
      saveOwnerLocation({
        address: locationForm.address,
        latitude: toNumberOrNull(locationForm.latitude),
        longitude: toNumberOrNull(locationForm.longitude),
        version: shop?.version,
      }),
    onSuccess: () => refreshAll('가게 주소와 좌표를 저장했어요.'),
  });

  const addManagerMutation = useMutation({
    mutationFn: () => addManager({
      name: managerForm.name.trim(),
      loginId: managerForm.loginId.trim(),
      password: managerForm.password,
    }),
    onSuccess: async () => {
      setManagerForm({ name: '', loginId: '', password: '' });
      await refreshAll('매니저 계정을 추가했어요.');
    },
  });

  const deleteManagerMutation = useMutation({
    mutationFn: (id) => deleteManager(id),
    onSuccess: () => refreshAll('매니저 계정을 삭제했어요.'),
  });

  async function handleAddressLookup(target, addressText) {
    setGeoNotice('');
    if (!addressText.trim()) {
      setGeoNotice('검색할 주소를 입력해 주세요.');
      return;
    }
    try {
      const result = await searchAddress(addressText.trim());
      setGeoNotice(result.message || '');
      if (result.found && result.point) {
        const setter = target === 'create' ? setCreateForm : setLocationForm;
        setter((prev) => ({
          ...prev,
          latitude: result.point.latitude ?? '',
          longitude: result.point.longitude ?? '',
        }));
      }
    } catch (error) {
      setGeoNotice(error.message || '주소를 찾지 못했어요.');
    }
  }

  if (!isStaff) {
    return (
      <RoleRequired
        session={session}
        roles={['OWNER', 'MANAGER']}
        title="사장님·매니저 전용 페이지예요"
        description="가게 운영 정보와 매니저 관리는 사장님 또는 매니저 계정으로 로그인한 뒤 이용할 수 있어요."
      />
    );
  }

  if (dashboardQuery.isPending) return <Loading />;
  if (dashboardQuery.isError) {
    return <ErrorMessage error={dashboardQuery.error} retry={() => dashboardQuery.refetch()} />;
  }

  const categories = categoriesQuery.data || [];
  const publication = dashboardQuery.data?.publication;
  const managers = dashboardQuery.data?.managers || [];
  const subtitleParts = [
    session.member.schoolName,
    `${session.member.name}님 (${roleLabel(role)})`,
  ].filter(Boolean);

  const publicationLabel = shop?.approved
    ? '학생 화면 공개 중'
    : publication?.status === '비공개'
      ? '공개 중지'
      : '관리자 승인 대기 중';

  const activeError =
    createMutation.error ||
    opsMutation.error ||
    basicMutation.error ||
    statusMutation.error ||
    locationMutation.error ||
    addManagerMutation.error ||
    deleteManagerMutation.error;

  return (
    <section className="stack-gap">
      <div className="page-heading">
        <div>
          <p className="eyebrow">OWNER &amp; MANAGER PORTAL</p>
          <h1>{isOwner ? '사장님 센터' : '매니저 센터'}</h1>
          <p className="muted">{subtitleParts.join(' · ')}</p>
        </div>
        <div className="inline-meta">
          {shop && (
            <span className={`badge ${shop.approved ? '' : 'student'}`}>
              {publicationLabel}
            </span>
          )}
          <button
            type="button"
            className="button small"
            disabled={dashboardQuery.isFetching}
            onClick={() => {
              syncedKeyRef.current = '';
              refreshAll('최신 가게 정보를 불러왔어요.');
            }}
          >
            {dashboardQuery.isFetching ? '새로고침 중…' : '↻ 새로고침'}
          </button>
        </div>
      </div>

      {notice && <p className="success-message" role="status">{notice}</p>}
      {activeError && <ErrorMessage error={activeError} />}

      {!shop ? (
        isOwner ? (
          <OwnerCreateShopForm
            createForm={createForm}
            setCreateForm={setCreateForm}
            categories={categories}
            geoNotice={geoNotice}
            onLookupAddress={(addr) => handleAddressLookup('create', addr)}
            onSubmit={(event) => {
              event.preventDefault();
              setNotice('');
              createMutation.mutate();
            }}
            isPending={createMutation.isPending}
          />
        ) : (
          <div className="panel feedback">
            <h2>아직 연결된 가게가 없어요</h2>
            <p className="muted">사장님 계정에서 먼저 가게를 등록하면 운영 정보를 관리할 수 있어요.</p>
          </div>
        )
      ) : (
        <>
          <section className="panel detail-layout">
            <div>
              <ProductImage src={resolveShopPhotoUrl(shop.photo)} name={shop.name} />
            </div>
            <div className="stack-gap">
              <div className="card-header-row">
                <div>
                  <span className="product-category">{shop.category}</span>
                  <h2 style={{ marginTop: 4 }}>{shop.name}</h2>
                  <p className="muted" style={{ marginBottom: 0 }}>
                    사업자번호 {shop.businessNo || '-'} · 대표 {shop.ownerName || '-'} · 버전 v{shop.version}
                  </p>
                </div>
                <span className="badge">{shop.status || '상태 없음'}</span>
              </div>

              <div>
                <p className="muted" style={{ fontSize: 12, marginBottom: 6 }}>빠른 영업 상태 변경</p>
                <div className="role-pills" role="group" aria-label="빠른 영업 상태 변경">
                  {SHOP_STATUSES.map((status) => (
                    <button
                      key={status}
                      type="button"
                      className={shop.status === status ? 'selected' : ''}
                      aria-pressed={shop.status === status}
                      disabled={statusMutation.isPending || shop.status === status}
                      onClick={() => {
                        setNotice('');
                        statusMutation.mutate(status);
                      }}
                    >
                      {status}
                    </button>
                  ))}
                </div>
              </div>

              <dl className="product-facts compact-facts">
                <div><dt>영업시간</dt><dd>{shop.hours || '(미입력)'}</dd></div>
                <div><dt>전화번호</dt><dd>{shop.phone || '(미입력)'}</dd></div>
                <div><dt>주소</dt><dd>{shop.address || '(미입력)'}</dd></div>
                <div><dt>여유 공간</dt><dd>{shop.space || '(미입력)'}</dd></div>
                {shop.event && <div><dt>이벤트·공지</dt><dd>{shop.event}</dd></div>}
              </dl>

              {publication && (
                <div className="info-box">
                  <strong>최근 공개 심사 이력:</strong> {publication.status}
                  {publication.note ? ` · 사유: ${publication.note}` : ''}
                  {publication.changedAt ? ` (${formatDateTime(publication.changedAt)})` : ''}
                </div>
              )}
            </div>
          </section>

          <div className="tab-strip" role="tablist">
            <button
              type="button"
              role="tab"
              aria-selected={tab === 'ops'}
              className={tab === 'ops' ? 'selected' : ''}
              onClick={() => setTab('ops')}
            >
              운영 정보 수정
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={tab === 'basic'}
              className={tab === 'basic' ? 'selected' : ''}
              onClick={() => setTab('basic')}
            >
              {isOwner ? '기본 정보·위치' : '기본 정보·위치 (조회)'}
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={tab === 'reviews'}
              className={tab === 'reviews' ? 'selected' : ''}
              onClick={() => setTab('reviews')}
            >
              AI 리뷰 요약
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={tab === 'history'}
              className={tab === 'history' ? 'selected' : ''}
              onClick={() => setTab('history')}
            >
              변경 이력
            </button>
            {isOwner && (
              <button
                type="button"
                role="tab"
                aria-selected={tab === 'managers'}
                className={tab === 'managers' ? 'selected' : ''}
                onClick={() => setTab('managers')}
              >
                매니저 관리 ({managers.length} / {MAX_MANAGERS})
              </button>
            )}
          </div>

          {tab === 'ops' && (
            <OwnerOpsTab
              opsForm={opsForm}
              setOpsForm={setOpsForm}
              onSubmit={(event) => {
                event.preventDefault();
                setNotice('');
                opsMutation.mutate();
              }}
              isPending={opsMutation.isPending}
            />
          )}

          {tab === 'basic' && (
            <OwnerBasicLocationTab
              isOwner={isOwner}
              shop={shop}
              categories={categories}
              basicForm={basicForm}
              setBasicForm={setBasicForm}
              locationForm={locationForm}
              setLocationForm={setLocationForm}
              geoNotice={geoNotice}
              onLookupAddress={(addr) => handleAddressLookup('location', addr)}
              onSaveBasic={(event) => {
                event.preventDefault();
                setNotice('');
                basicMutation.mutate();
              }}
              onSaveLocation={(event) => {
                event.preventDefault();
                setNotice('');
                locationMutation.mutate();
              }}
              isSavingBasic={basicMutation.isPending}
              isSavingLocation={locationMutation.isPending}
            />
          )}

          {tab === 'reviews' && (
            <section className="panel">
              <h2>우리 가게 학생 리뷰 · AI 분석 요약</h2>
              <p className="muted" style={{ marginBottom: 4 }}>
                학생들이 남긴 별점과 리뷰를 바탕으로 AI가 장점, 참고사항, 자주 언급된 메뉴를 요약합니다.
              </p>
              <ShopReviewSection shopId={shop.id} shopName={shop.name} session={session} readOnly />
            </section>
          )}

          {tab === 'history' && <OwnerHistoryTab historyQuery={historyQuery} />}

          {tab === 'managers' && isOwner && (
            <OwnerManagersTab
              managers={managers}
              maxManagers={MAX_MANAGERS}
              managerForm={managerForm}
              setManagerForm={setManagerForm}
              onAddManager={() => {
                setNotice('');
                addManagerMutation.mutate();
              }}
              onDeleteManager={(id) => {
                setNotice('');
                deleteManagerMutation.mutate(id);
              }}
              isAdding={addManagerMutation.isPending}
              isDeleting={deleteManagerMutation.isPending}
            />
          )}
        </>
      )}
    </section>
  );
}
