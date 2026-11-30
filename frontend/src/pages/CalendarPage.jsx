import { useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { request } from '../api/client.js';
import { createEvent, getEvents, getOfficialEvents } from '../api/events.js';

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토'];
const LOGIN_PATH = '/login?next=/calendar';

function todayInSeoul() {
  return new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Seoul' }).format(new Date());
}

function moveMonth(month, step) {
  const [year, number] = month.split('-').map(Number);
  return new Date(Date.UTC(year, number - 1 + step, 1)).toISOString().slice(0, 7);
}

function eventIncludes(event, date) {
  return event.start <= date && (event.end || event.start) >= date;
}

function sourceUrl(value) {
  try {
    const url = new URL(value);
    return ['https:', 'http:'].includes(url.protocol) ? url.href : null;
  } catch {
    return null;
  }
}

// 학교와 작성자는 입력 폼에서 받지 않고 로그인한 학생을 기준으로 서버가 결정한다.
export default function CalendarPage({ session }) {
  const member = session?.member;
  const isStudent = session?.authenticated && member?.role === 'STUDENT';
  const today = todayInSeoul();
  const [month, setMonth] = useState(today.slice(0, 7));
  const [selectedDay, setSelectedDay] = useState('');
  const [category, setCategory] = useState('전체');
  const [formOpen, setFormOpen] = useState(false);
  const [success, setSuccess] = useState('');
  const submitLock = useRef(false);
  const queryClient = useQueryClient();
  const eventsKey = ['campus-events', member?.id, member?.schoolName];

  const studentQuery = useQuery({
    queryKey: eventsKey,
    queryFn: getEvents,
    enabled: Boolean(isStudent),
  });
  const campusQuery = useQuery({
    queryKey: ['calendar-campus', member?.id, member?.schoolName],
    queryFn: () => request('/api/campus'),
    enabled: Boolean(isStudent),
  });
  const officialQuery = useQuery({
    queryKey: ['official-campus-events'],
    queryFn: getOfficialEvents,
    enabled: Boolean(isStudent),
    staleTime: 5 * 60 * 1000,
  });

  const registration = useMutation({
    mutationFn: (input) => createEvent(input, studentQuery.data?.csrfToken),
    retry: false,
    onSuccess: async (created) => {
      setMonth(created.start.slice(0, 7));
      setSelectedDay(created.start);
      setCategory('전체');
      setFormOpen(false);
      setSuccess('행사를 등록했어요. 같은 학교 학생들이 달력에서 볼 수 있어요.');
      await queryClient.invalidateQueries({ queryKey: eventsKey });
    },
  });

  // 기본 학교로 잘못 표시하지 않도록 로그인 학생의 학교와 조회된 학교를 대조한다.
  const sameSchool = Boolean(
    isStudent && member.schoolName && campusQuery.data?.name === member.schoolName,
  );
  const officialEvents = sameSchool
    ? (officialQuery.data?.campuses?.[campusQuery.data.code] || []).map((event) => ({
        ...event,
        student: false,
      }))
    : [];
  const studentEvents = isStudent
    ? (studentQuery.data?.events || []).map((event) => ({ ...event, student: true }))
    : [];
  const events = [...officialEvents, ...studentEvents]
    .filter((event) => category === '전체' || event.category === category)
    .sort((a, b) => a.start.localeCompare(b.start) || a.title.localeCompare(b.title, 'ko'));
  const monthEvents = events.filter(
    (event) => event.start.slice(0, 7) <= month && (event.end || event.start).slice(0, 7) >= month,
  );
  const listedEvents = selectedDay
    ? monthEvents.filter((event) => eventIncludes(event, selectedDay))
    : monthEvents;
  const [year, monthNumber] = month.split('-').map(Number);
  const firstWeekday = new Date(Date.UTC(year, monthNumber - 1, 1)).getUTCDay();
  const numberOfDays = new Date(Date.UTC(year, monthNumber, 0)).getUTCDate();
  const numberOfCells = Math.ceil((firstWeekday + numberOfDays) / 7) * 7;
  const loading = isStudent && (studentQuery.isPending || campusQuery.isPending || officialQuery.isPending);

  function changeMonth(value) {
    setMonth(value);
    setSelectedDay('');
  }

  async function submitEvent(event) {
    event.preventDefault();
    if (submitLock.current || registration.isPending || !studentQuery.data?.csrfToken) return;
    const form = event.currentTarget;
    if (!form.reportValidity()) return;
    submitLock.current = true;
    setSuccess('');
    const values = Object.fromEntries(new FormData(form));
    const input = {
      title: values.title.trim(),
      start: values.start,
      category: values.category,
      location: values.location.trim(),
      audience: values.audience.trim(),
    };
    try {
      await registration.mutateAsync(input);
    } catch {
      // useMutation의 오류 상태를 폼에 표시하고 사용자가 입력한 내용은 유지한다.
    } finally {
      submitLock.current = false;
    }
  }

  return (
    <section>
      <div className="page-heading">
        <div>
          <p className="eyebrow">CAMPUS CALENDAR</p>
          <h1>{isStudent && member.schoolName ? `${member.schoolName} 학교 일정` : '학교 일정'}</h1>
          <p className="muted">축제, 학과 MT, 동아리 행사를 같은 학교 학생들과 공유해요.</p>
        </div>
        {isStudent ? (
          <button
            type="button"
            className="button primary"
            aria-expanded={formOpen}
            aria-controls="student-event-form"
            onClick={() => {
              registration.reset();
              setSuccess('');
              setFormOpen(!formOpen);
            }}
            disabled={registration.isPending}
          >
            {formOpen ? '등록 폼 닫기' : '＋ 일정 등록'}
          </button>
        ) : (
          <Link className="button primary" to={LOGIN_PATH}>＋ 일정 등록</Link>
        )}
      </div>

      {!isStudent ? (
        <div className="panel">
          <h2>{session?.authenticated ? '학생 계정으로 이용해 주세요' : '우리 학교 일정을 확인해 보세요'}</h2>
          <p className="muted">
            {session?.authenticated
              ? '학교 행사 조회와 등록은 학생 계정으로 이용할 수 있어요.'
              : '로그인하면 우리 학교 공지와 학생들이 등록한 행사를 함께 볼 수 있어요.'}
          </p>
          {!session?.authenticated && <Link className="button" to={LOGIN_PATH}>로그인하고 일정 보기</Link>}
        </div>
      ) : (
        <>
          {success && <p className="success-message" role="status">{success}</p>}
          {studentQuery.isError && (
            <div className="error-message" role="alert">
              <p>학생 행사를 불러오지 못했어요. {studentQuery.error.message}</p>
              <button type="button" className="button" onClick={() => studentQuery.refetch()}>학생 행사 다시 불러오기</button>
            </div>
          )}
          {(officialQuery.isError || campusQuery.isError) && (
            <div className="error-message" role="alert">
              <p>학교 공지를 불러오지 못했어요. 학생 행사와 별도로 다시 확인할 수 있어요.</p>
              <button type="button" className="button" onClick={() => {
                officialQuery.refetch();
                campusQuery.refetch();
              }}>학교 공지 다시 불러오기</button>
            </div>
          )}

          {formOpen && (
            <section className="panel event-form" id="student-event-form" aria-labelledby="event-form-title">
              <h2 id="event-form-title">학교 행사 등록</h2>
              <p className="muted">{member.schoolName} 학생들에게 공개돼요. 학교 공식 공지와는 구분해서 표시해요.</p>
              <form onSubmit={submitEvent}>
                <fieldset disabled={registration.isPending}>
                  <div className="form-grid">
                    <label className="field">행사명
                      <input name="title" maxLength={100} required placeholder="예: 컴퓨터공학과 봄 MT" autoFocus />
                    </label>
                    <label className="field">날짜
                      <input name="start" type="date" required min="1000-01-01" max="9999-12-31"
                        defaultValue={selectedDay || (month === today.slice(0, 7) ? today : `${month}-01`)} />
                    </label>
                    <label className="field">종류
                      <select name="category" defaultValue="행사">
                        <option value="행사">행사 (학과 MT·동아리 등)</option>
                        <option value="축제">축제</option>
                      </select>
                    </label>
                    <label className="field">장소
                      <input name="location" maxLength={120} required placeholder="예: 학생회관 2층" />
                    </label>
                    <label className="field">참여 대상
                      <input name="audience" maxLength={120} required placeholder="예: 컴퓨터공학과 학생, 전체 학생" />
                    </label>
                  </div>
                  {registration.isError && <p className="error-message" role="alert">{registration.error.message}</p>}
                  {!studentQuery.data?.csrfToken && <p className="muted">학생 행사 조회를 완료한 뒤 등록할 수 있어요.</p>}
                  <button type="submit" className="button primary"
                    disabled={registration.isPending || !studentQuery.data?.csrfToken}>
                    {registration.isPending ? '등록 중…' : '행사 등록'}
                  </button>
                </fieldset>
              </form>
            </section>
          )}

          {loading && <p className="muted" role="status">학교 일정을 불러오는 중이에요…</p>}
          <div className="calendar-layout" aria-busy={loading}>
            <section className="panel calendar-month" aria-labelledby="calendar-month-title">
              <div className="calendar-toolbar">
                <h2 id="calendar-month-title">{year}년 {monthNumber}월</h2>
                <div>
                  <button type="button" className="button" aria-label="이전 달" disabled={month <= '1000-01'}
                    onClick={() => changeMonth(moveMonth(month, -1))}>‹</button>
                  <button type="button" className="button" onClick={() => changeMonth(today.slice(0, 7))}>오늘</button>
                  <button type="button" className="button" aria-label="다음 달" disabled={month >= '9999-12'}
                    onClick={() => changeMonth(moveMonth(month, 1))}>›</button>
                </div>
              </div>
              <table className="calendar-grid" aria-labelledby="calendar-month-title">
                <thead><tr>{WEEKDAYS.map((day) => <th key={day} scope="col">{day}</th>)}</tr></thead>
                <tbody>
                  {Array.from({ length: numberOfCells / 7 }, (_, week) => (
                    <tr key={week}>
                      {Array.from({ length: 7 }, (_, weekday) => {
                        const day = week * 7 + weekday - firstWeekday + 1;
                        if (day < 1 || day > numberOfDays) return <td key={weekday} />;
                        const date = `${month}-${String(day).padStart(2, '0')}`;
                        const daily = monthEvents.filter((event) => eventIncludes(event, date));
                        return (
                          <td key={weekday}>
                            <button type="button" className="calendar-day"
                              aria-label={`${monthNumber}월 ${day}일, 일정 ${daily.length}건`}
                              aria-pressed={selectedDay === date}
                              aria-current={date === today ? 'date' : undefined}
                              onClick={() => setSelectedDay(selectedDay === date ? '' : date)}>
                              {day}
                              <span className="calendar-dots" aria-hidden="true">
                                {daily.some((event) => !event.student) && <i className="official" />}
                                {daily.some((event) => event.student) && <i className="student" />}
                              </span>
                            </button>
                          </td>
                        );
                      })}
                    </tr>
                  ))}
                </tbody>
              </table>
              <div className="calendar-filter" role="group" aria-label="일정 종류 필터">
                {['전체', '축제', '학사', '행사'].map((kind) => (
                  <button type="button" key={kind} className="button" aria-pressed={category === kind}
                    onClick={() => { setCategory(kind); setSelectedDay(''); }}>{kind}</button>
                ))}
              </div>
              <p className="muted calendar-legend">● 공지·참고 일정　<span>● 학생 등록 행사</span></p>
            </section>

            <section className="panel calendar-events" aria-labelledby="calendar-events-title">
              <div className="calendar-toolbar">
                <h2 id="calendar-events-title">{selectedDay ? `${monthNumber}월 ${Number(selectedDay.slice(-2))}일` : `${monthNumber}월`} 일정 <small>{listedEvents.length}건</small></h2>
                {selectedDay && <button type="button" className="button" onClick={() => setSelectedDay('')}>한 달 전체</button>}
              </div>
              {!loading && listedEvents.length === 0 && <p className="muted">선택한 기간에 등록된 일정이 없어요.</p>}
              <ul className="event-list">
                {listedEvents.map((event, index) => {
                  const url = sourceUrl(event.url);
                  return (
                    <li className="event-item" key={`${event.student}-${event.start}-${event.title}-${index}`}>
                      <div className="event-meta">
                        <span className={`badge ${event.student ? 'student' : 'official'}`}>
                          {event.student ? '학생 등록 행사' : event.sourceLabel || '공식 일정'}
                        </span>
                        <span>{event.category}</span>
                        <time dateTime={event.start}>{event.start}{event.end && event.end !== event.start ? ` ~ ${event.end}` : ''}</time>
                      </div>
                      <h3>{event.title}</h3>
                      {event.student ? (
                        <dl className="event-details">
                          <dt>장소</dt><dd>{event.location}</dd>
                          <dt>참여 대상</dt><dd>{event.audience}</dd>
                        </dl>
                      ) : url && <a href={url} target="_blank" rel="noopener noreferrer">{event.sourceLabel ? '출처 보기' : '공식 안내'} ↗</a>}
                    </li>
                  );
                })}
              </ul>
              {sameSchool && officialQuery.data?.asOf && (
                <p className="muted">공지 확인일 {officialQuery.data.asOf} · 공지·참고 일정은 실시간으로 갱신되지 않아요.</p>
              )}
            </section>
          </div>
        </>
      )}
    </section>
  );
}
