import React, { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { onAuthStateChanged, signInWithPopup, signOut, type User } from 'firebase/auth';
import { collection, doc, getDocs, onSnapshot, query, where } from 'firebase/firestore';
import { auth, db, googleProvider, handleFirestoreError, OperationType } from '../lib/firebase';
import { canMemberEditModule, canMemberViewModule } from '../domain/access';
import type {
  AppModule,
  CoScholasticEntry,
  MarkEditLog,
  MarkEntryDoc,
  Organisation,
  OrgMember,
  School,
  Student,
  Teacher,
  TeacherScope,
  TermInfo,
  UserAccount,
} from '../domain/types';
import { ensureUserAccount, fetchAccessibleSchools } from './firestoreRepo';

export type WorkspaceSection = 'HOME' | 'STUDENTS' | 'ACADEMICS' | 'FINANCE' | 'MANAGE';

export type ActiveRoute =
  | 'home'
  | 'students-hub'
  | 'students-register'
  | 'students-enquiry'
  | 'students-import'
  | 'students-certificates'
  | 'students-remarks'
  | 'students-gate'
  | 'students-birthdays'
  | 'students-promotion'
  | 'academics-hub'
  | 'academics-marks'
  | 'academics-pending-marks'
  | 'academics-co-scholastic'
  | 'academics-exams'
  | 'academics-reports'
  | 'academics-result-analysis'
  | 'academics-attendance'
  | 'academics-timetable'
  | 'academics-diary'
  | 'academics-teachers'
  | 'academics-staff-attendance'
  | 'academics-workload'
  | 'finance-hub'
  | 'finance-fees'
  | 'finance-fee-register'
  | 'finance-cashbook'
  | 'finance-salary'
  | 'finance-transport'
  | 'finance-stock'
  | 'manage-hub'
  | 'manage-members'
  | 'manage-schools'
  | 'manage-settings'
  | 'manage-backup'
  | 'manage-subscription';

interface OrgContextValue {
  authUser: User | null;
  authReady: boolean;
  userAccount: UserAccount | null;
  activeOrgId: string | null;
  activeOrg: Organisation | null;
  activeMember: OrgMember | null;
  teacherScope: TeacherScope | null;
  schools: School[];
  activeSchoolId: string | null;
  activeSchool: School | null;
  activeSession: string;
  students: Student[];
  marks: MarkEntryDoc[];
  markEditLogs: MarkEditLog[];
  coScholastic: CoScholasticEntry[];
  termInfo: TermInfo[];
  teachers: Teacher[];
  isOnline: boolean;
  isHindi: boolean;
  isDark: boolean;
  pinnedRoutes: ActiveRoute[];
  toggleHindi: () => void;
  toggleDark: () => void;
  togglePinRoute: (route: ActiveRoute) => void;
  signInWithGoogle: () => Promise<void>;
  logout: () => Promise<void>;
  selectOrg: (orgId: string | null) => void;
  selectSchool: (schoolId: string) => void;
  selectSession: (session: string) => void;
  refreshSchools: () => Promise<void>;
  canView: (mod: AppModule) => boolean;
  canEdit: (mod: AppModule) => boolean;
  isOwner: boolean;
  activeRoute: ActiveRoute;
  setActiveRoute: (route: ActiveRoute) => void;
  toastMessage: string | null;
  showToast: (msg: string) => void;
}

const OrgContext = createContext<OrgContextValue | null>(null);

const LS_ORG = 'src_active_org_id';
const LS_SCHOOL = 'src_active_school_id';
const LS_LANG = 'src_lang_hi';
const LS_DARK = 'src_theme_dark';
const LS_PINS = 'src_pinned_routes';

export const OrgProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [authUser, setAuthUser] = useState<User | null>(null);
  const [authReady, setAuthReady] = useState(false);
  const [userAccount, setUserAccount] = useState<UserAccount | null>(null);

  const [activeOrgId, setActiveOrgId] = useState<string | null>(() =>
    localStorage.getItem(LS_ORG)
  );
  const [activeOrg, setActiveOrg] = useState<Organisation | null>(null);
  const [activeMember, setActiveMember] = useState<OrgMember | null>(null);
  const [teacherScope, setTeacherScope] = useState<TeacherScope | null>(null);
  const [schools, setSchools] = useState<School[]>([]);
  const [activeSchoolId, setActiveSchoolId] = useState<string | null>(() =>
    localStorage.getItem(LS_SCHOOL)
  );
  const [selectedSessionOverride, setSelectedSessionOverride] = useState<string | null>(null);

  const [students, setStudents] = useState<Student[]>([]);
  const [marks, setMarks] = useState<MarkEntryDoc[]>([]);
  const [markEditLogs, setMarkEditLogs] = useState<MarkEditLog[]>([]);
  const [coScholastic, setCoScholastic] = useState<CoScholasticEntry[]>([]);
  const [termInfo, setTermInfo] = useState<TermInfo[]>([]);
  const [teachers, setTeachers] = useState<Teacher[]>([]);

  const [isOnline, setIsOnline] = useState<boolean>(() => navigator.onLine);
  const [isHindi, setIsHindi] = useState<boolean>(() => localStorage.getItem(LS_LANG) === '1');
  const [isDark, setIsDark] = useState<boolean>(() => localStorage.getItem(LS_DARK) === '1');
  const [pinnedRoutes, setPinnedRoutes] = useState<ActiveRoute[]>(() => {
    try {
      const raw = localStorage.getItem(LS_PINS);
      return raw ? (JSON.parse(raw) as ActiveRoute[]) : ['academics-marks', 'academics-reports', 'finance-fees', 'academics-attendance'];
    } catch {
      return ['academics-marks', 'academics-reports', 'finance-fees', 'academics-attendance'];
    }
  });
  const [activeRoute, setActiveRoute] = useState<ActiveRoute>('home');
  const [toastMessage, setToastMessage] = useState<string | null>(null);

  const showToast = useCallback((msg: string) => {
    setToastMessage(msg);
    window.setTimeout(() => {
      setToastMessage((prev) => (prev === msg ? null : prev));
    }, 3500);
  }, []);

  useEffect(() => {
    document.documentElement.classList.toggle('dark', isDark);
    localStorage.setItem(LS_DARK, isDark ? '1' : '0');
  }, [isDark]);

  useEffect(() => {
    const onOnline = () => setIsOnline(true);
    const onOffline = () => setIsOnline(false);
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);
    return () => {
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
    };
  }, []);

  // Auth listener
  useEffect(() => {
    const unsub = onAuthStateChanged(auth, async (u) => {
      setAuthUser(u);
      if (u) {
        try {
          await ensureUserAccount({
            uid: u.uid,
            name: u.displayName || u.email?.split('@')[0] || 'User',
            email: u.email || '',
          });
        } catch (err) {
          handleFirestoreError(err, OperationType.WRITE, `users/${u.uid}`);
        }
      } else {
        setUserAccount(null);
        setActiveOrgId(null);
        setActiveOrg(null);
        setActiveMember(null);
        setSchools([]);
      }
      setAuthReady(true);
    });
    return () => unsub();
  }, []);

  // User account live snapshot
  useEffect(() => {
    if (!authUser) return;
    const unsub = onSnapshot(
      doc(db, 'users', authUser.uid),
      (snap) => {
        if (snap.exists()) {
          const data = snap.data() as UserAccount;
          setUserAccount(data);
          // Auto-select single active org if none chosen
          if (!activeOrgId) {
            const firstActive = data.memberships.find((m) => m.status === 'active');
            if (firstActive && data.memberships.filter((m) => m.status === 'active').length === 1) {
              setActiveOrgId(firstActive.orgId);
              localStorage.setItem(LS_ORG, firstActive.orgId);
            }
          }
        }
      },
      (err) => handleFirestoreError(err, OperationType.GET, `users/${authUser.uid}`)
    );
    return () => unsub();
  }, [authUser, activeOrgId]);

  // Org & member & teacherScope snapshots
  useEffect(() => {
    if (!authUser || !activeOrgId) {
      setActiveOrg(null);
      setActiveMember(null);
      setTeacherScope(null);
      setSchools([]);
      return;
    }

    const unsubOrg = onSnapshot(
      doc(db, 'organisations', activeOrgId),
      (snap) => {
        if (snap.exists()) {
          setActiveOrg({ ...(snap.data() as Organisation), id: snap.id });
        } else {
          setActiveOrg(null);
        }
      },
      (err) => handleFirestoreError(err, OperationType.GET, `organisations/${activeOrgId}`)
    );

    const unsubMem = onSnapshot(
      doc(db, 'organisations', activeOrgId, 'members', authUser.uid),
      (snap) => {
        if (snap.exists()) {
          setActiveMember(snap.data() as OrgMember);
        } else {
          setActiveMember(null);
        }
      },
      (err) =>
        handleFirestoreError(err, OperationType.GET, `organisations/${activeOrgId}/members/${authUser.uid}`)
    );

    const unsubScope = onSnapshot(
      doc(db, 'organisations', activeOrgId, 'teacherScopes', authUser.uid),
      (snap) => {
        setTeacherScope(snap.exists() ? (snap.data() as TeacherScope) : null);
      },
      () => {
        setTeacherScope(null);
      }
    );

    return () => {
      unsubOrg();
      unsubMem();
      unsubScope();
    };
  }, [authUser, activeOrgId]);

  const refreshSchools = useCallback(async () => {
    if (!activeOrgId || !activeMember) {
      setSchools([]);
      return;
    }
    const list = await fetchAccessibleSchools(activeOrgId, activeMember);
    setSchools(list);
    setActiveSchoolId((prev) => {
      if (prev && list.some((s) => s.id === prev)) return prev;
      const first = list.find((s) => s.active) ?? list[0] ?? null;
      if (first) localStorage.setItem(LS_SCHOOL, first.id);
      return first?.id ?? null;
    });
  }, [activeOrgId, activeMember]);

  useEffect(() => {
    refreshSchools();
  }, [refreshSchools]);

  const activeSession = useMemo(() => {
    return selectedSessionOverride || activeOrg?.settings?.currentSession || '2026-27';
  }, [selectedSessionOverride, activeOrg]);

  const activeSchool = useMemo(
    () => schools.find((s) => s.id === activeSchoolId) ?? schools[0] ?? null,
    [schools, activeSchoolId]
  );

  // Live core academic collections for active school + session
  useEffect(() => {
    if (!activeOrgId || !activeSchoolId || !activeMember || activeMember.status !== 'active') {
      setStudents([]);
      setMarks([]);
      setMarkEditLogs([]);
      setCoScholastic([]);
      setTermInfo([]);
      setTeachers([]);
      return;
    }

    const canStudents =
      activeMember.role === 'OWNER' ||
      canMemberViewModule(activeMember, 'students') ||
      canMemberViewModule(activeMember, 'studentRegister') ||
      canMemberViewModule(activeMember, 'marks') ||
      canMemberViewModule(activeMember, 'coScholastic') ||
      canMemberViewModule(activeMember, 'reports') ||
      canMemberViewModule(activeMember, 'fees') ||
      canMemberViewModule(activeMember, 'attendance') ||
      canMemberViewModule(activeMember, 'resultAnalysis') ||
      canMemberViewModule(activeMember, 'certificates') ||
      canMemberViewModule(activeMember, 'transport') ||
      canMemberViewModule(activeMember, 'exams') ||
      canMemberViewModule(activeMember, 'sessionPromotion') ||
      canMemberViewModule(activeMember, 'classDiary') ||
      canMemberViewModule(activeMember, 'studentRemarks') ||
      canMemberViewModule(activeMember, 'gate');

    const unsubs: Array<() => void> = [];

    if (canStudents) {
      const sq = query(
        collection(db, 'organisations', activeOrgId, 'schools', activeSchoolId, 'students'),
        where('session', '==', activeSession)
      );
      unsubs.push(
        onSnapshot(
          sq,
          (snap) => {
            setStudents(snap.docs.map((d) => ({ ...(d.data() as Student), id: d.id })));
          },
          () => setStudents([])
        )
      );
    } else {
      setStudents([]);
    }

    const canMarks =
      activeMember.role === 'OWNER' ||
      canMemberViewModule(activeMember, 'marks') ||
      canMemberViewModule(activeMember, 'reports') ||
      canMemberViewModule(activeMember, 'resultAnalysis') ||
      canMemberViewModule(activeMember, 'sessionPromotion');

    if (canMarks) {
      unsubs.push(
        onSnapshot(
          collection(db, 'organisations', activeOrgId, 'schools', activeSchoolId, 'marks'),
          (snap) => setMarks(snap.docs.map((d) => ({ ...(d.data() as MarkEntryDoc), id: d.id }))),
          () => setMarks([])
        )
      );
    } else {
      setMarks([]);
    }

    if (activeMember.role === 'OWNER' || canMemberViewModule(activeMember, 'marks')) {
      unsubs.push(
        onSnapshot(
          collection(db, 'organisations', activeOrgId, 'schools', activeSchoolId, 'markEditLogs'),
          (snap) => setMarkEditLogs(snap.docs.map((d) => ({ ...(d.data() as MarkEditLog), id: d.id }))),
          () => setMarkEditLogs([])
        )
      );
    }

    if (
      activeMember.role === 'OWNER' ||
      canMemberViewModule(activeMember, 'coScholastic') ||
      canMemberViewModule(activeMember, 'reports')
    ) {
      unsubs.push(
        onSnapshot(
          collection(db, 'organisations', activeOrgId, 'schools', activeSchoolId, 'coScholastic'),
          (snap) =>
            setCoScholastic(snap.docs.map((d) => ({ ...(d.data() as CoScholasticEntry), id: d.id }))),
          () => setCoScholastic([])
        )
      );
      unsubs.push(
        onSnapshot(
          collection(db, 'organisations', activeOrgId, 'schools', activeSchoolId, 'termInfo'),
          (snap) => setTermInfo(snap.docs.map((d) => ({ ...(d.data() as TermInfo), id: d.id }))),
          () => setTermInfo([])
        )
      );
    }

    // Load teachers once if permitted
    if (
      activeMember.role === 'OWNER' ||
      canMemberViewModule(activeMember, 'teachers') ||
      canMemberViewModule(activeMember, 'exams') ||
      canMemberViewModule(activeMember, 'resultAnalysis') ||
      canMemberViewModule(activeMember, 'classDiary') ||
      canMemberViewModule(activeMember, 'salary') ||
      canMemberEditModule(activeMember, 'timetable')
    ) {
      getDocs(collection(db, 'organisations', activeOrgId, 'teachers'))
        .then((snap) => setTeachers(snap.docs.map((d) => ({ ...(d.data() as Teacher), id: d.id }))))
        .catch(() => setTeachers([]));
    } else {
      setTeachers([]);
    }

    return () => {
      unsubs.forEach((u) => u());
    };
  }, [activeOrgId, activeSchoolId, activeSession, activeMember]);

  const signInWithGoogle = useCallback(async () => {
    await signInWithPopup(auth, googleProvider);
  }, []);

  const logout = useCallback(async () => {
    await signOut(auth);
    localStorage.removeItem(LS_ORG);
    localStorage.removeItem(LS_SCHOOL);
    setActiveRoute('home');
  }, []);

  const selectOrg = useCallback((orgId: string | null) => {
    setActiveOrgId(orgId);
    setSelectedSessionOverride(null);
    setActiveRoute('home');
    if (orgId) localStorage.setItem(LS_ORG, orgId);
    else localStorage.removeItem(LS_ORG);
  }, []);

  const selectSchool = useCallback((schoolId: string) => {
    setActiveSchoolId(schoolId);
    localStorage.setItem(LS_SCHOOL, schoolId);
  }, []);

  const selectSession = useCallback((session: string) => {
    setSelectedSessionOverride(session);
  }, []);

  const toggleHindi = useCallback(() => {
    setIsHindi((prev) => {
      const next = !prev;
      localStorage.setItem(LS_LANG, next ? '1' : '0');
      return next;
    });
  }, []);

  const toggleDark = useCallback(() => {
    setIsDark((prev) => !prev);
  }, []);

  const togglePinRoute = useCallback((route: ActiveRoute) => {
    setPinnedRoutes((prev) => {
      const exists = prev.includes(route);
      const next = exists ? prev.filter((r) => r !== route) : [...prev.slice(-5), route];
      localStorage.setItem(LS_PINS, JSON.stringify(next));
      return next;
    });
  }, []);

  const canView = useCallback(
    (mod: AppModule) => canMemberViewModule(activeMember, mod),
    [activeMember]
  );

  const canEdit = useCallback(
    (mod: AppModule) => canMemberEditModule(activeMember, mod),
    [activeMember]
  );

  const isOwner = activeMember?.role === 'OWNER';

  const value: OrgContextValue = {
    authUser,
    authReady,
    userAccount,
    activeOrgId,
    activeOrg,
    activeMember,
    teacherScope,
    schools,
    activeSchoolId,
    activeSchool,
    activeSession,
    students,
    marks,
    markEditLogs,
    coScholastic,
    termInfo,
    teachers,
    isOnline,
    isHindi,
    isDark,
    pinnedRoutes,
    toggleHindi,
    toggleDark,
    togglePinRoute,
    signInWithGoogle,
    logout,
    selectOrg,
    selectSchool,
    selectSession,
    refreshSchools,
    canView,
    canEdit,
    isOwner,
    activeRoute,
    setActiveRoute,
    toastMessage,
    showToast,
  };

  return <OrgContext.Provider value={value}>{children}</OrgContext.Provider>;
};

export function useOrg(): OrgContextValue {
  const ctx = useContext(OrgContext);
  if (!ctx) throw new Error('useOrg must be used inside OrgProvider');
  return ctx;
}
