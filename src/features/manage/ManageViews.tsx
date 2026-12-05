import React, { useEffect, useState } from 'react';
import JSZip from 'jszip';
import {
  ArrowRight,
  Building2,
  CreditCard,
  Download,
  FileArchive,
  KeyRound,
  Plus,
  Settings,
  Shield,
  Users,
} from 'lucide-react';
import { doc, serverTimestamp, Timestamp, updateDoc, writeBatch } from 'firebase/firestore';
import { db } from '../../lib/firebase';
import { useOrg } from '../../store/OrgContext';
import {
  addAuditLogEntry,
  approveJoinRequestAtomic,
  fetchCollectionList,
  makeSafeId,
  rejectJoinRequest,
  writeGenericDoc,
  type FeeReceipt,
  type InviteCodeDoc,
  type JoinRequest,
  type SalaryMonthlyRecord,
  type SavedRole,
  type SchoolSignature,
} from '../../store/firestoreRepo';
import {
  ALL_MODULES,
  getEffectiveRoleDisplay,
  normalizePermissions,
  ROLE_PRESETS,
} from '../../domain/access';
import {
  createDefaultClasses,
  createDefaultClassGroups,
  t,
  todayIsoDate,
} from '../../domain/defaults';
import type { AccessLevel, AuditLogEntry, ModulePermissionMap, OrgMember, School } from '../../domain/types';
import { downloadBlob, downloadTextFile, toCsvString } from '../../utils/csvUtils';
import {
  Button,
  Card,
  EmptyState,
  Input,
  Modal,
  SectionHeader,
  Select,
  StatusDot,
  fileToCompressedBase64,
} from '../../components/ui/Primitives';

export const ManageHubView: React.FC = () => {
  const { setActiveRoute, canView, isOwner, isHindi } = useOrg();
  const cards = [
    { route: 'manage-members' as const, en: 'Members, RBAC & Audit Log', hi: 'सदस्य व अधिकार', desc: '23-module permissions, join requests, invite codes & audit trail', show: canView('members'), icon: Users },
    { route: 'manage-schools' as const, en: 'Schools, Classes & Subjects', hi: 'स्कूल व कक्षाएँ', desc: 'Multi-branch profiles, logos, class groups & subjects', show: isOwner || canView('settings'), icon: Building2 },
    { route: 'manage-settings' as const, en: 'Academic Settings & Signatures', hi: 'सेटिंग्स व हस्ताक्षर', desc: 'Pass %, sessions, exam open windows, signatures & JSON backup', show: isOwner || canView('settings'), icon: Settings },
    { route: 'manage-backup' as const, en: 'Backup ZIP Export', hi: 'बैकअप ZIP निर्यात', desc: 'Multi-CSV organisation archive including Owner payroll CSV', show: isOwner, icon: FileArchive },
    { route: 'manage-subscription' as const, en: 'Plan & Billing Status', hi: 'योजना स्थिति', desc: 'Web workspace status & Android Play Billing info', show: true, icon: CreditCard },
  ].filter((c) => c.show);

  return (
    <div className="space-y-6">
      <SectionHeader
        title={t(isHindi, 'संगठन प्रबंधन', 'Organisation Management')}
        subtitle="Access control, multi-school setup, academic rules & backups"
      />
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
        {cards.map((c) => {
          const Icon = c.icon;
          return (
            <Card key={c.route} className="p-5 flex flex-col justify-between hover:border-[#0E4A6F]/50 transition-colors">
              <div>
                <div className="w-9 h-9 rounded-lg bg-[#0E4A6F]/10 text-[#0E4A6F] dark:text-sky-300 flex items-center justify-center mb-3">
                  <Icon className="w-4 h-4" />
                </div>
                <h3 className="text-sm font-semibold">{t(isHindi, c.hi, c.en)}</h3>
                <p className="text-xs text-slate-500 mt-1">{c.desc}</p>
              </div>
              <Button variant="outline" size="sm" className="mt-4 w-full justify-between" onClick={() => setActiveRoute(c.route)}>
                <span>Open</span>
                <ArrowRight className="w-3.5 h-3.5" />
              </Button>
            </Card>
          );
        })}
      </div>
    </div>
  );
};

export const MembersView: React.FC = () => {
  const { authUser, activeOrgId, activeOrg, activeMember, schools, isOwner, canEdit, showToast } = useOrg();
  const editable = canEdit('members');
  const [tab, setTab] = useState<'MEMBERS' | 'REQUESTS' | 'INVITES' | 'AUDIT'>('MEMBERS');
  const [members, setMembers] = useState<OrgMember[]>([]);
  const [requests, setRequests] = useState<JoinRequest[]>([]);
  const [invites, setInvites] = useState<InviteCodeDoc[]>([]);
  const [savedRoles, setSavedRoles] = useState<SavedRole[]>([]);
  const [auditLogs, setAuditLogs] = useState<AuditLogEntry[]>([]);

  const [editingMember, setEditingMember] = useState<OrgMember | null>(null);
  const [editPerms, setEditPerms] = useState<ModulePermissionMap>(ROLE_PRESETS[1].permissions);
  const [editRole, setEditRole] = useState<'OFFICE_OPERATOR' | 'TEACHER' | 'OTHER'>('TEACHER');
  const [editAllSchools, setEditAllSchools] = useState(true);
  const [editSchools, setEditSchools] = useState<string[]>([]);

  const [inviteOpen, setInviteOpen] = useState(false);
  const [inviteRole, setInviteRole] = useState<'OFFICE_OPERATOR' | 'TEACHER' | 'OTHER'>('TEACHER');

  const refresh = async () => {
    if (!activeOrgId) return;
    const [mem, req, inv, sr, aud] = await Promise.all([
      fetchCollectionList<OrgMember>(['organisations', activeOrgId, 'members']),
      fetchCollectionList<JoinRequest>(['organisations', activeOrgId, 'joinRequests']),
      fetchCollectionList<InviteCodeDoc>(['organisations', activeOrgId, 'inviteCodes']),
      fetchCollectionList<SavedRole>(['organisations', activeOrgId, 'savedRoles']),
      isOwner ? fetchCollectionList<AuditLogEntry>(['organisations', activeOrgId, 'auditLog']) : Promise.resolve([]),
    ]);
    setMembers(mem);
    setRequests(req.filter((r) => r.status === 'pending'));
    setInvites(inv);
    setSavedRoles(sr);
    setAuditLogs(aud);
  };

  useEffect(() => {
    refresh();
  }, [activeOrgId, isOwner]);

  const handleSaveMemberPerms = async () => {
    if (!activeOrgId || !editingMember || !authUser) return;
    const nextPerms = { ...editPerms };
    if (!isOwner) {
      nextPerms.salary = editingMember.permissions?.salary ?? 'none';
    }
    await updateDoc(doc(db, 'organisations', activeOrgId, 'members', editingMember.uid), {
      role: editRole,
      allSchools: editAllSchools,
      schools: editAllSchools ? [] : editSchools,
      permissions: nextPerms,
      updatedAt: serverTimestamp(),
    });
    await addAuditLogEntry({
      orgId: activeOrgId,
      actorUid: authUser.uid,
      actorName: activeMember?.name || 'Admin',
      action: 'UPDATE_MEMBER_ACCESS',
      targetType: 'member',
      targetId: editingMember.uid,
      summary: `Updated ${editingMember.name} permissions (${editRole})`,
    });
    showToast('Member access updated.');
    setEditingMember(null);
    refresh();
  };

  const handleCreateInvite = async () => {
    if (!activeOrgId || !activeOrg || !authUser) return;
    const preset = ROLE_PRESETS.find((r) => r.role === inviteRole) ?? ROLE_PRESETS[1];
    const code = `INV${Math.random().toString(36).slice(2, 8).toUpperCase()}`;
    const expires = Timestamp.fromMillis(Date.now() + 7 * 86400000);
    await writeGenericDoc(
      ['organisations', activeOrgId, 'inviteCodes', code],
      {
        code,
        orgId: activeOrgId,
        orgName: activeOrg.name,
        presetRole: inviteRole,
        allSchools: true,
        schools: [],
        permissions: preset.permissions,
        createdByUid: authUser.uid,
        expiresAt: expires,
        usedByUid: '',
      },
      true
    );
    showToast(`Created invite code: ${code}`);
    setInviteOpen(false);
    refresh();
  };

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Members, 23-Module RBAC & Invites"
        subtitle={`${members.length} members · ${requests.length} pending join requests · ${savedRoles.length} custom roles`}
        actions={
          <div className="flex flex-wrap gap-2">
            <Button size="sm" variant={tab === 'MEMBERS' ? 'primary' : 'outline'} onClick={() => setTab('MEMBERS')}>Members</Button>
            <Button size="sm" variant={tab === 'REQUESTS' ? 'primary' : 'outline'} onClick={() => setTab('REQUESTS')}>Requests ({requests.length})</Button>
            <Button size="sm" variant={tab === 'INVITES' ? 'primary' : 'outline'} onClick={() => setTab('INVITES')}>Invite Codes</Button>
            {isOwner && <Button size="sm" variant={tab === 'AUDIT' ? 'primary' : 'outline'} onClick={() => setTab('AUDIT')}>Audit Log</Button>}
            {isOwner && <Button size="sm" variant="secondary" onClick={() => setInviteOpen(true)}><KeyRound className="w-3.5 h-3.5" />Create Invite</Button>}
          </div>
        }
      />

      {tab === 'MEMBERS' && (
        <Card className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
              <tr><th className="px-4 py-3">Name</th><th className="px-4 py-3">Email</th><th className="px-4 py-3">Role</th><th className="px-4 py-3">Status</th><th className="px-4 py-3 text-right">Access</th></tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
              {members.map((m) => (
                <tr key={m.uid}>
                  <td className="px-4 py-2.5 font-medium">{m.name}</td>
                  <td className="px-4 py-2.5 text-xs text-slate-500">{m.email}</td>
                  <td className="px-4 py-2.5 text-xs font-semibold">{getEffectiveRoleDisplay(m)}</td>
                  <td className="px-4 py-2.5"><StatusDot tone={m.status === 'active' ? 'emerald' : 'rose'} label={m.status} /></td>
                  <td className="px-4 py-2.5 text-right">
                    {editable && m.role !== 'OWNER' && (
                      <Button
                        size="sm"
                        variant="outline"
                        onClick={() => {
                          setEditingMember(m);
                          setEditRole(m.role === 'OFFICE_OPERATOR' || m.role === 'TEACHER' ? m.role : 'OTHER');
                          setEditAllSchools(m.allSchools);
                          setEditSchools(m.schools ?? []);
                          setEditPerms(normalizePermissions(m.permissions));
                        }}
                      >
                        <Shield className="w-3.5 h-3.5" />Edit 23 Modules
                      </Button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      )}

      {tab === 'REQUESTS' && (
        <div className="space-y-3">
          {requests.length === 0 ? (
            <EmptyState title="No pending join requests" description="Staff requesting to join with your organisation code will appear here." />
          ) : (
            requests.map((r) => (
              <Card key={r.uid} className="p-4 flex flex-wrap items-center justify-between gap-3">
                <div>
                  <div className="font-semibold text-sm">{r.name} ({r.requestedRole})</div>
                  <div className="text-xs text-slate-500">{r.email} · {r.phone} · {r.message}</div>
                </div>
                {editable && activeOrgId && authUser && (
                  <div className="flex gap-2">
                    <Button
                      size="sm"
                      variant="secondary"
                      onClick={async () => {
                        const preset = ROLE_PRESETS.find((p) => p.role === r.requestedRole) ?? ROLE_PRESETS[1];
                        await approveJoinRequestAtomic({
                          orgId: activeOrgId,
                          req: r,
                          role: r.requestedRole,
                          allSchools: true,
                          schools: [],
                          permissions: preset.permissions,
                          actorUid: authUser.uid,
                          actorName: activeMember?.name || 'Owner',
                        });
                        showToast(`Approved ${r.name}`);
                        refresh();
                      }}
                    >
                      Approve
                    </Button>
                    <Button
                      size="sm"
                      variant="outline"
                      onClick={async () => {
                        await rejectJoinRequest({ orgId: activeOrgId, reqUid: r.uid, actorUid: authUser.uid, reason: 'Declined by admin' });
                        refresh();
                      }}
                    >
                      Reject
                    </Button>
                  </div>
                )}
              </Card>
            ))
          )}
        </div>
      )}

      {tab === 'INVITES' && (
        <Card className="p-4 space-y-2">
          {invites.length === 0 ? (
            <div className="text-sm text-slate-500">No invite codes generated yet.</div>
          ) : (
            invites.map((inv) => (
              <div key={inv.code} className="flex justify-between items-center border-b pb-2 text-sm">
                <div>
                  <span className="font-mono-tabular font-bold">{inv.code}</span> · {inv.presetRole}
                </div>
                <span className="text-xs text-slate-500">{inv.usedByUid ? 'Redeemed' : 'Active'}</span>
              </div>
            ))
          )}
        </Card>
      )}

      {tab === 'AUDIT' && (
        <Card className="p-4 space-y-2 max-h-[60vh] overflow-y-auto text-xs">
          {auditLogs.map((a) => (
            <div key={a.id} className="border-b pb-2 flex justify-between">
              <span><strong>{a.actorName}</strong> · {a.action} · {a.summary}</span>
            </div>
          ))}
        </Card>
      )}

      <Modal open={Boolean(editingMember)} onClose={() => setEditingMember(null)} title={`Permissions: ${editingMember?.name || ''}`} maxWidth="max-w-3xl">
        {editingMember && (
          <div className="space-y-4">
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <Select label="Role Preset" value={editRole} onChange={(e) => {
                const role = e.target.value as 'OFFICE_OPERATOR' | 'TEACHER' | 'OTHER';
                setEditRole(role);
                const p = ROLE_PRESETS.find((x) => x.role === role);
                if (p) setEditPerms(p.permissions);
              }}>
                <option value="TEACHER">Teacher</option>
                <option value="OFFICE_OPERATOR">Office Operator</option>
                <option value="OTHER">Other / Custom</option>
              </Select>
              <label className="flex items-center gap-2 text-sm pt-5">
                <input type="checkbox" checked={editAllSchools} onChange={(e) => setEditAllSchools(e.target.checked)} />
                Access All Schools ({schools.length})
              </label>
            </div>
            {!editAllSchools && (
              <div className="flex flex-wrap gap-2">
                {schools.map((s) => (
                  <label key={s.id} className="flex items-center gap-1.5 text-xs border rounded px-2.5 py-1">
                    <input
                      type="checkbox"
                      checked={editSchools.includes(s.id)}
                      onChange={(e) =>
                        setEditSchools((prev) =>
                          e.target.checked ? [...prev, s.id] : prev.filter((id) => id !== s.id)
                        )
                      }
                    />
                    {s.name}
                  </label>
                ))}
              </div>
            )}
            <div className="max-h-72 overflow-y-auto divide-y divide-slate-100 dark:divide-slate-800 border rounded-lg">
              {ALL_MODULES.map((mod) => {
                const disabled = mod.key === 'salary' && !isOwner;
                return (
                  <div key={mod.key} className="flex items-center justify-between px-3 py-2 text-xs">
                    <div>
                      <span className="font-semibold">{mod.label}</span>
                      <span className="text-slate-400 ml-2">({mod.section})</span>
                    </div>
                    <div className="flex gap-1">
                      {(['none', 'view', 'edit'] as AccessLevel[]).map((lvl) => (
                        <button
                          key={lvl}
                          type="button"
                          disabled={disabled}
                          onClick={() => setEditPerms({ ...editPerms, [mod.key]: lvl })}
                          className={`px-2 py-1 rounded uppercase font-semibold cursor-pointer ${
                            editPerms[mod.key] === lvl
                              ? 'bg-[#0E4A6F] text-white'
                              : 'bg-slate-100 dark:bg-slate-800 text-slate-600'
                          } disabled:opacity-40`}
                        >
                          {lvl}
                        </button>
                      ))}
                    </div>
                  </div>
                );
              })}
            </div>
            <div className="flex justify-end gap-2">
              <Button variant="outline" onClick={() => setEditingMember(null)}>Cancel</Button>
              <Button onClick={handleSaveMemberPerms}>Save Permissions</Button>
            </div>
          </div>
        )}
      </Modal>

      <Modal open={inviteOpen} onClose={() => setInviteOpen(false)} title="Create 1-Time Invite Code">
        <div className="space-y-4">
          <Select label="Role Preset" value={inviteRole} onChange={(e) => setInviteRole(e.target.value as 'OFFICE_OPERATOR' | 'TEACHER' | 'OTHER')}>
            <option value="TEACHER">Teacher</option>
            <option value="OFFICE_OPERATOR">Office Operator</option>
            <option value="OTHER">Other Staff</option>
          </Select>
          <div className="flex justify-end gap-2">
            <Button variant="outline" onClick={() => setInviteOpen(false)}>Cancel</Button>
            <Button onClick={handleCreateInvite}>Generate Code</Button>
          </div>
        </div>
      </Modal>
    </div>
  );
};

export const SchoolsView: React.FC = () => {
  const { activeOrgId, schools, refreshSchools, canEdit, isOwner, showToast } = useOrg();
  const editable = isOwner || canEdit('settings');
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<School | null>(null);
  const [name, setName] = useState('');
  const [address, setAddress] = useState('');
  const [mobile, setMobile] = useState('');
  const [email, setEmail] = useState('');
  const [logo, setLogo] = useState('');

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId) return;
    const id = editing?.id || makeSafeId('sch');
    await writeGenericDoc(
      ['organisations', activeOrgId, 'schools', id],
      {
        schoolKey: id,
        name: name.trim(),
        address: address.trim(),
        mobile: mobile.trim(),
        email: email.trim(),
        logoBase64: logo,
        active: true,
        classGroups: editing?.classGroups ?? createDefaultClassGroups(),
        classes: editing?.classes ?? createDefaultClasses(),
        printClassTeacherNameOnReports: editing?.printClassTeacherNameOnReports ?? true,
        checkReportCardsReadyBeforeBatch: editing?.checkReportCardsReadyBeforeBatch ?? false,
        openExamsForTeachers: editing?.openExamsForTeachers ?? ['UT1', 'HALF_YEARLY', 'UT2', 'ANNUAL'],
        classTeacherNamesBySection: editing?.classTeacherNamesBySection ?? {},
        autoFillReportAttendance: editing?.autoFillReportAttendance ?? true,
        classTeacherAttendanceEditDaysBack: editing?.classTeacherAttendanceEditDaysBack ?? 7,
      },
      !editing
    );
    await refreshSchools();
    showToast(editing ? 'School updated.' : 'School created.');
    setModalOpen(false);
  };

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Schools, Logos & Class Structure"
        subtitle="Multi-school branch management with per-school logos and subject templates"
        actions={
          editable ? (
            <Button size="sm" onClick={() => { setEditing(null); setName(''); setAddress(''); setMobile(''); setEmail(''); setLogo(''); setModalOpen(true); }}>
              <Plus className="w-4 h-4" />Add School Branch
            </Button>
          ) : undefined
        }
      />

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {schools.map((s) => (
          <Card key={s.id} className="p-5 flex justify-between items-start gap-4">
            <div className="flex gap-3">
              {s.logoBase64 ? (
                <img src={s.logoBase64} alt={s.name} className="w-12 h-12 rounded-lg object-cover border" />
              ) : (
                <div className="w-12 h-12 rounded-lg bg-[#0E4A6F]/10 text-[#0E4A6F] flex items-center justify-center font-bold">
                  {s.name.charAt(0)}
                </div>
              )}
              <div>
                <h3 className="font-bold text-sm">{s.name}</h3>
                <p className="text-xs text-slate-500">{s.address || 'No address'}</p>
                <p className="text-xs text-slate-500 mt-1">{s.classes.length} classes · {s.classGroups.length} subject groups</p>
              </div>
            </div>
            {editable && (
              <Button
                size="sm"
                variant="outline"
                onClick={() => {
                  setEditing(s);
                  setName(s.name);
                  setAddress(s.address);
                  setMobile(s.mobile);
                  setEmail(s.email);
                  setLogo(s.logoBase64);
                  setModalOpen(true);
                }}
              >
                Edit
              </Button>
            )}
          </Card>
        ))}
      </div>

      <Modal open={modalOpen} onClose={() => setModalOpen(false)} title={editing ? `Edit ${editing.name}` : 'Add School Branch'}>
        <form onSubmit={handleSave} className="space-y-3">
          <Input label="School Name *" value={name} onChange={(e) => setName(e.target.value)} required />
          <Input label="Address" value={address} onChange={(e) => setAddress(e.target.value)} />
          <div className="grid grid-cols-2 gap-2">
            <Input label="Mobile" value={mobile} onChange={(e) => setMobile(e.target.value)} />
            <Input label="Email" value={email} onChange={(e) => setEmail(e.target.value)} />
          </div>
          <div>
            <span className="block text-xs font-medium text-slate-600 dark:text-slate-300 mb-1">School Logo</span>
            <input
              type="file"
              accept="image/*"
              onChange={async (e) => {
                const f = e.target.files?.[0];
                if (f) setLogo(await fileToCompressedBase64(f));
              }}
              className="text-xs"
            />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setModalOpen(false)}>Cancel</Button>
            <Button type="submit">Save School</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
};

export const SettingsView: React.FC = () => {
  const { authUser, activeOrgId, activeOrg, activeSchool, isHindi, isDark, toggleHindi, toggleDark, canEdit, isOwner, showToast } = useOrg();
  const editable = isOwner || canEdit('settings');
  const [passPercent, setPassPercent] = useState(activeOrg?.settings?.passPercent ?? 33);
  const [showPhoto, setShowPhoto] = useState(activeOrg?.settings?.showPhotoAndAdmOnAnnual ?? true);
  const [showRank, setShowRank] = useState(activeOrg?.settings?.showClassRank ?? true);
  const [signatures, setSignatures] = useState<SchoolSignature[]>([]);

  useEffect(() => {
    if (!activeOrgId || !activeSchool) return;
    fetchCollectionList<SchoolSignature>(['organisations', activeOrgId, 'schoolSignatures'], activeSchool.id)
      .then(setSignatures)
      .catch(() => setSignatures([]));
  }, [activeOrgId, activeSchool?.id]);

  const handleSaveSettings = async () => {
    if (!activeOrgId || !activeOrg) return;
    await updateDoc(doc(db, 'organisations', activeOrgId), {
      settings: {
        ...activeOrg.settings,
        passPercent: Math.max(1, Math.min(100, Number(passPercent) || 33)),
        showPhotoAndAdmOnAnnual: showPhoto,
        showClassRank: showRank,
      },
      updatedAt: serverTimestamp(),
    });
    showToast('Organisation settings saved.');
  };

  return (
    <div className="space-y-5">
      <SectionHeader title="Settings, Signatures & Appearance" subtitle="Academic rules, report card toggles, digital signatures & legal documents" />

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
        <Card className="p-5 space-y-4">
          <h3 className="text-sm font-semibold">Report Card & Pass Rules</h3>
          <Input label="Minimum Pass Percentage (%)" type="number" min={1} max={100} value={passPercent} onChange={(e) => setPassPercent(Number(e.target.value))} disabled={!editable} />
          <label className="flex items-center gap-2 text-sm">
            <input type="checkbox" checked={showPhoto} onChange={(e) => setShowPhoto(e.target.checked)} disabled={!editable} />
            Show Photo & Admission No on Annual Card
          </label>
          <label className="flex items-center gap-2 text-sm">
            <input type="checkbox" checked={showRank} onChange={(e) => setShowRank(e.target.checked)} disabled={!editable} />
            Show Competition Class Rank on Report Cards
          </label>
          {editable && <Button size="sm" onClick={handleSaveSettings}>Save Academic Settings</Button>}
        </Card>

        <Card className="p-5 space-y-4">
          <h3 className="text-sm font-semibold">Appearance, Language & Legal</h3>
          <div className="flex flex-wrap gap-2">
            <Button size="sm" variant="outline" onClick={toggleDark}>{isDark ? 'Switch to Light Mode' : 'Switch to Dark Mode'}</Button>
            <Button size="sm" variant="outline" onClick={toggleHindi}>{isHindi ? 'Switch to English' : 'हिन्दी में बदलें'}</Button>
          </div>
          <div className="pt-2 border-t border-slate-200 dark:border-slate-800 flex flex-wrap gap-4 text-xs text-[#0E4A6F] dark:text-sky-300">
            <a href="/privacy.html" target="_blank" rel="noreferrer" className="hover:underline">Privacy Policy</a>
            <a href="/support.html" target="_blank" rel="noreferrer" className="hover:underline">Support Guide</a>
            <a href="/delete-account.html" target="_blank" rel="noreferrer" className="hover:underline">Delete Account Policy</a>
          </div>
        </Card>
      </div>

      {isOwner && activeSchool && activeOrgId && authUser && (
        <Card className="p-5 space-y-3">
          <h3 className="text-sm font-semibold">Digital Signatures & School Seal ({signatures.filter((s) => s.active).length} active)</h3>
          <p className="text-xs text-slate-500">Upload Principal Signature or School Seal (&lt;100 KB) for printed A4 report cards.</p>
          <input
            type="file"
            accept="image/*"
            onChange={async (e) => {
              const f = e.target.files?.[0];
              if (!f) return;
              const b64 = await fileToCompressedBase64(f, 95000);
              const batch = writeBatch(db);
              batch.set(doc(db, 'organisations', activeOrgId, 'schoolSignatures', makeSafeId('sig')), {
                schoolId: activeSchool.id,
                slot: 'PRINCIPAL',
                label: 'Principal Signature',
                teacherId: '',
                imageBase64: b64,
                widthPx: 320,
                heightPx: 120,
                effectiveFrom: todayIsoDate(),
                active: true,
                createdBy: authUser.uid,
                createdAt: serverTimestamp(),
              });
              await batch.commit();
              showToast('Principal signature uploaded.');
            }}
            className="text-xs"
          />
        </Card>
      )}
    </div>
  );
};

export const BackupExportView: React.FC = () => {
  const { activeOrgId, activeSchool, activeSession, students, marks, showToast } = useOrg();
  const [exporting, setExporting] = useState(false);

  const handleExportZip = async () => {
    if (!activeOrgId || !activeSchool) return;
    setExporting(true);
    try {
      const [receipts, salaries] = await Promise.all([
        fetchCollectionList<FeeReceipt>(['organisations', activeOrgId, 'feeReceipts'], activeSchool.id),
        fetchCollectionList<SalaryMonthlyRecord>(['organisations', activeOrgId, 'salaryMonthlyRecords'], activeSchool.id).catch(() => [] as SalaryMonthlyRecord[]),
      ]);

      const zip = new JSZip();
      zip.file(
        'students.csv',
        toCsvString(
          ['AdmNo', 'Name', 'FatherName', 'Class', 'Section', 'RollNo', 'Mobile', 'Status'],
          students.map((s) => [s.admNo, s.name, s.fatherName, s.className, s.section, s.rollNo, s.mobile, s.status ?? 'ACTIVE'])
        )
      );
      zip.file(
        'marks.csv',
        toCsvString(
          ['StudentId', 'Class', 'Subject', 'Component', 'RawValue'],
          marks.map((m) => [m.studentId, m.className, m.subjectName, m.componentKey, m.rawValue])
        )
      );
      zip.file(
        'fee_receipts.csv',
        toCsvString(
          ['ReceiptNo', 'Date', 'Student', 'Class', 'AmountPaid', 'Mode', 'Status'],
          receipts.map((r) => [r.receiptNumber, r.receiptDateIso, r.studentName, r.className, r.amountPaid, r.paymentMode, r.status])
        )
      );
      zip.file(
        'staff_salary.csv',
        toCsvString(
          ['Month', 'Staff', 'Designation', 'GrossRs', 'NetPayableRs', 'Status', 'PaidDate'],
          salaries.map((s) => [s.yearMonth, s.staffName, s.designation, s.grossEarningsRs, s.netPayableRs, s.status, s.paidDateIso])
        )
      );

      const blob = await zip.generateAsync({ type: 'blob' });
      downloadBlob(blob, `${activeSchool.name.replace(/\s+/g, '_')}_Backup_${activeSession}.zip`);
      showToast('Full ZIP archive downloaded.');
    } finally {
      setExporting(false);
    }
  };

  const handleJsonExport = () => {
    const payload = JSON.stringify({ school: activeSchool, session: activeSession, students, marks }, null, 2);
    downloadTextFile(payload, `school_backup_${activeSession}.json`, 'application/json');
  };

  return (
    <div className="space-y-5">
      <SectionHeader title="Backup & Export Archive" subtitle="Owner-only multi-CSV ZIP archive (includes staff_salary.csv) & JSON snapshot" />
      <Card className="p-6 flex flex-wrap gap-3">
        <Button onClick={handleExportZip} disabled={exporting}>
          <Download className="w-4 h-4" />{exporting ? 'Packaging ZIP...' : 'Download Multi-CSV ZIP'}
        </Button>
        <Button variant="outline" onClick={handleJsonExport}>
          <Download className="w-4 h-4" />Download JSON Snapshot
        </Button>
      </Card>
    </div>
  );
};

export const SubscriptionPlaceholderView: React.FC = () => {
  const { activeOrg } = useOrg();
  return (
    <div className="space-y-5">
      <SectionHeader title="Plan & Billing Status" subtitle="Web workspace status & Android mobile billing notice" />
      <Card className="p-6 space-y-3 text-sm">
        <div className="font-semibold">Organisation: {activeOrg?.name} ({activeOrg?.code})</div>
        <p className="text-slate-600 dark:text-slate-300">
          This React web application includes full multi-school academic, attendance, timetable, fee, cash book, and payroll functionality without in-app web ads.
        </p>
        <p className="text-xs text-slate-500">
          Note: Native Google Play Billing subscriptions and AdMob rewarded/banner slots remain mobile-only features (TODO: web Stripe checkout if web billing is added later).
        </p>
      </Card>
    </div>
  );
};
