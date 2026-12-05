import React, { useState } from 'react';
import {
  Building2,
  CheckCircle2,
  KeyRound,
  LogOut,
  Plus,
  School as SchoolIcon,
  ShieldCheck,
  UserPlus,
} from 'lucide-react';
import { useOrg } from '../../store/OrgContext';
import {
  createOrganisationAtomic,
  lookupOrgByCode,
  redeemInviteCodeAtomic,
  submitJoinRequest,
} from '../../store/firestoreRepo';
import { isValidOrgCodeFormat, sanitizeOrgCode } from '../../domain/access';
import { t } from '../../domain/defaults';
import { Button, Card, Input, Modal, Select, fileToCompressedBase64 } from '../ui/Primitives';

export const SignInScreen: React.FC = () => {
  const { signInWithGoogle, isHindi, toggleHindi } = useOrg();
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const handleSignIn = async () => {
    setError('');
    setLoading(true);
    try {
      await signInWithGoogle();
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Sign-in failed. Please try again.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen flex flex-col justify-between bg-[#F1F6FB] dark:bg-[#0B141E] p-6">
      <div className="flex justify-end">
        <button
          type="button"
          onClick={toggleHindi}
          className="px-3 py-1.5 rounded-lg border border-slate-300 dark:border-slate-700 bg-white dark:bg-[#13202E] text-xs font-medium text-slate-700 dark:text-slate-200"
        >
          {isHindi ? 'English' : 'हिन्दी'}
        </button>
      </div>

      <div className="max-w-md w-full mx-auto">
        <Card className="p-8">
          <div className="flex items-center gap-3 mb-6">
            <div className="w-11 h-11 rounded-xl bg-[#0E4A6F] text-white flex items-center justify-center">
              <SchoolIcon className="w-6 h-6" />
            </div>
            <div>
              <h1 className="text-xl font-bold text-slate-900 dark:text-slate-100">
                {t(isHindi, 'स्कूल रिपोर्ट कार्ड', 'School Report Card')}
              </h1>
              <p className="text-xs text-slate-500 dark:text-slate-400">
                {t(
                  isHindi,
                  'मल्टी-स्कूल परीक्षा, शुल्क, समय सारणी व उपस्थिति मंच',
                  'Multi-School Marks, Report Cards, Fees & Academic Operations'
                )}
              </p>
            </div>
          </div>

          <div className="space-y-3 text-sm text-slate-600 dark:text-slate-300 mb-6">
            <p className="flex items-start gap-2.5">
              <CheckCircle2 className="w-4 h-4 text-[#0D6E75] shrink-0 mt-0.5" />
              <span>
                {t(
                  isHindi,
                  'यूनिफाइड 10/30/60 अंक प्रविष्टि, A4 रिपोर्ट कार्ड PDF और बैच ZIP निर्यात',
                  'Unified 10/30/60 marks entry, A4 Landscape & Portrait PDF report cards'
                )}
              </span>
            </p>
            <p className="flex items-start gap-2.5">
              <CheckCircle2 className="w-4 h-4 text-[#0D6E75] shrink-0 mt-0.5" />
              <span>
                {t(
                  isHindi,
                  '23 मॉड्यूल भूमिका-आधारित पहुँच, ऑफ़लाइन कैश व क्लाउड सिंक',
                  '23-module role access control, offline cache & real-time cloud sync'
                )}
              </span>
            </p>
            <p className="flex items-start gap-2.5">
              <CheckCircle2 className="w-4 h-4 text-[#0D6E75] shrink-0 mt-0.5" />
              <span>
                {t(
                  isHindi,
                  'शुल्क रसीदें, रोकड़ बही, स्टाफ वेतन, परिवहन व छात्र उपस्थिति',
                  'Fee receipts, cash book, staff payroll, transport & daily attendance'
                )}
              </span>
            </p>
          </div>

          {error && (
            <div className="mb-4 rounded-lg border border-rose-200 bg-rose-50 dark:border-rose-900 dark:bg-rose-950/40 px-3 py-2 text-xs text-rose-700 dark:text-rose-300">
              {error}
            </div>
          )}

          <Button
            onClick={handleSignIn}
            disabled={loading}
            className="w-full py-2.5 text-sm"
          >
            {loading
              ? t(isHindi, 'साइन इन हो रहा है...', 'Signing in...')
              : t(isHindi, 'Google से साइन इन करें', 'Sign in with Google')}
          </Button>
        </Card>
      </div>

      <div className="text-center text-xs text-slate-500 flex items-center justify-center gap-4">
        <a href="/privacy.html" target="_blank" rel="noreferrer" className="hover:underline">
          Privacy Policy
        </a>
        <a href="/support.html" target="_blank" rel="noreferrer" className="hover:underline">
          Support
        </a>
        <a href="/delete-account.html" target="_blank" rel="noreferrer" className="hover:underline">
          Delete Account
        </a>
      </div>
    </div>
  );
};

export const OrgOnboardingScreen: React.FC = () => {
  const { authUser, userAccount, selectOrg, logout, isHindi, showToast } = useOrg();
  const [createOpen, setCreateOpen] = useState(false);
  const [joinOpen, setJoinOpen] = useState(false);

  // Create Org form state
  const [orgName, setOrgName] = useState('');
  const [orgCode, setOrgCode] = useState('');
  const [codeStatus, setCodeStatus] = useState<'idle' | 'checking' | 'available' | 'taken'>('idle');
  const [contactMobile, setContactMobile] = useState('');
  const [contactEmail, setContactEmail] = useState(authUser?.email || '');
  const [schoolName, setSchoolName] = useState('');
  const [schoolAddress, setSchoolAddress] = useState('');
  const [schoolLogo, setSchoolLogo] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [formError, setFormError] = useState('');

  // Join Org form state
  const [joinCode, setJoinCode] = useState('');
  const [joinMode, setJoinMode] = useState<'REQUEST' | 'INVITE'>('REQUEST');
  const [foundOrg, setFoundOrg] = useState<{ orgId: string; name: string; code: string } | null>(null);
  const [joinRole, setJoinRole] = useState<'TEACHER' | 'OFFICE_OPERATOR' | 'OTHER'>('TEACHER');
  const [joinPhone, setJoinPhone] = useState('');
  const [joinMessage, setJoinMessage] = useState('');
  const [inviteCodeInput, setInviteCodeInput] = useState('');

  const handleCheckCode = async (raw: string) => {
    const clean = sanitizeOrgCode(raw);
    setOrgCode(clean);
    if (!isValidOrgCodeFormat(clean)) {
      setCodeStatus('idle');
      return;
    }
    setCodeStatus('checking');
    try {
      const res = await lookupOrgByCode(clean);
      setCodeStatus(res.available ? 'available' : 'taken');
    } catch {
      setCodeStatus('idle');
    }
  };

  const handleCreateOrg = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!authUser || !userAccount) return;
    setFormError('');
    if (!isValidOrgCodeFormat(orgCode)) {
      setFormError('Organisation code must be 4–30 lowercase letters, numbers, or hyphens.');
      return;
    }
    if (orgName.trim().length < 2 || schoolName.trim().length < 2) {
      setFormError('Please enter both Organisation name and First School name.');
      return;
    }
    setSubmitting(true);
    try {
      const { orgId } = await createOrganisationAtomic({
        uid: authUser.uid,
        userName: authUser.displayName || userAccount.name,
        userEmail: authUser.email || userAccount.email,
        orgName,
        orgCode,
        contactMobile,
        contactEmail,
        schoolName,
        schoolAddress,
        schoolMobile: contactMobile,
        schoolEmail: contactEmail,
        schoolLogoBase64: schoolLogo,
        currentUserAccount: userAccount,
      });
      showToast('Organisation and first school created!');
      setCreateOpen(false);
      selectOrg(orgId);
    } catch (err) {
      setFormError(err instanceof Error ? err.message : 'Failed to create organisation.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleFindOrg = async () => {
    setFormError('');
    const clean = sanitizeOrgCode(joinCode);
    if (!isValidOrgCodeFormat(clean)) {
      setFormError('Enter a valid organisation code (4–30 chars).');
      return;
    }
    const res = await lookupOrgByCode(clean);
    if (res.available || !res.reservation) {
      setFoundOrg(null);
      setFormError('No organisation found with that code.');
    } else {
      setFoundOrg({
        orgId: res.reservation.orgId,
        name: res.reservation.name,
        code: clean,
      });
    }
  };

  const handleJoinSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!authUser || !userAccount || !foundOrg) return;
    setSubmitting(true);
    setFormError('');
    try {
      if (joinMode === 'INVITE') {
        await redeemInviteCodeAtomic({
          orgId: foundOrg.orgId,
          inviteCode: inviteCodeInput,
          uid: authUser.uid,
          name: authUser.displayName || userAccount.name,
          email: authUser.email || userAccount.email,
          mobile: joinPhone,
          currentUserAccount: userAccount,
        });
        showToast(`Joined ${foundOrg.name}!`);
        setJoinOpen(false);
        selectOrg(foundOrg.orgId);
      } else {
        await submitJoinRequest({
          orgId: foundOrg.orgId,
          orgName: foundOrg.name,
          orgCode: foundOrg.code,
          uid: authUser.uid,
          name: authUser.displayName || userAccount.name,
          email: authUser.email || userAccount.email,
          phone: joinPhone,
          requestedRole: joinRole,
          message: joinMessage,
          currentUserAccount: userAccount,
        });
        showToast('Join request sent to organisation Owner/Admin.');
        setJoinOpen(false);
      }
    } catch (err) {
      setFormError(err instanceof Error ? err.message : 'Failed to process join request.');
    } finally {
      setSubmitting(false);
    }
  };

  const activeMemberships = (userAccount?.memberships ?? []).filter((m) => m.status === 'active');
  const pendingReqs = userAccount?.pendingRequests ?? [];

  return (
    <div className="min-h-screen bg-[#F1F6FB] dark:bg-[#0B141E] p-6">
      <div className="max-w-3xl mx-auto space-y-6">
        <div className="flex items-center justify-between">
          <div>
            <h1 className="text-xl font-bold text-slate-900 dark:text-slate-100">
              {t(isHindi, 'अपना संगठन चुनें या बनाएँ', 'Choose or Create an Organisation')}
            </h1>
            <p className="text-sm text-slate-500 dark:text-slate-400">
              {authUser?.email}
            </p>
          </div>
          <Button variant="outline" size="sm" onClick={logout}>
            <LogOut className="w-4 h-4" />
            {t(isHindi, 'साइन आउट', 'Sign Out')}
          </Button>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <Card className="p-5 flex flex-col justify-between">
            <div>
              <div className="w-10 h-10 rounded-lg bg-[#0E4A6F]/10 text-[#0E4A6F] dark:text-sky-300 flex items-center justify-center mb-3">
                <Plus className="w-5 h-5" />
              </div>
              <h2 className="text-base font-semibold text-slate-900 dark:text-slate-100">
                {t(isHindi, 'नया संगठन बनाएँ', 'Create New Organisation')}
              </h2>
              <p className="text-sm text-slate-500 dark:text-slate-400 mt-1">
                {t(
                  isHindi,
                  'स्कूल/संस्था मालिक के रूप में शुरुआत करें और अपना पहला स्कूल जोड़ें।',
                  'Start as Owner, reserve a unique org code, and configure your first school.'
                )}
              </p>
            </div>
            <div className="mt-4">
              <Button onClick={() => { setFormError(''); setCreateOpen(true); }} className="w-full">
                <Building2 className="w-4 h-4" />
                {t(isHindi, 'संगठन बनाएँ', 'Create Organisation')}
              </Button>
            </div>
          </Card>

          <Card className="p-5 flex flex-col justify-between">
            <div>
              <div className="w-10 h-10 rounded-lg bg-[#0D6E75]/10 text-[#0D6E75] dark:text-teal-300 flex items-center justify-center mb-3">
                <UserPlus className="w-5 h-5" />
              </div>
              <h2 className="text-base font-semibold text-slate-900 dark:text-slate-100">
                {t(isHindi, 'मौजूदा संगठन से जुड़ें', 'Join Existing Organisation')}
              </h2>
              <p className="text-sm text-slate-500 dark:text-slate-400 mt-1">
                {t(
                  isHindi,
                  'संगठन कोड से अनुरोध भेजें या 1-टाइम आमंत्रण कोड का उपयोग करें।',
                  'Enter an organisation code to request access or redeem a 1-time invite code.'
                )}
              </p>
            </div>
            <div className="mt-4">
              <Button
                variant="secondary"
                onClick={() => { setFormError(''); setFoundOrg(null); setJoinOpen(true); }}
                className="w-full"
              >
                <KeyRound className="w-4 h-4" />
                {t(isHindi, 'कोड से जुड़ें', 'Join with Code')}
              </Button>
            </div>
          </Card>
        </div>

        {activeMemberships.length > 0 && (
          <Card className="p-5">
            <h3 className="text-sm font-semibold text-slate-900 dark:text-slate-100 mb-3">
              {t(isHindi, 'आपके संगठन', 'Your Organisations')}
            </h3>
            <div className="divide-y divide-slate-200 dark:divide-slate-800">
              {activeMemberships.map((m) => (
                <div key={m.orgId} className="py-3 flex items-center justify-between gap-3">
                  <div>
                    <div className="text-sm font-medium text-slate-900 dark:text-slate-100">
                      {m.orgName}
                    </div>
                    <div className="text-xs text-slate-500">
                      Code: <span className="font-mono-tabular">{m.orgCode}</span> · Role: {m.role}
                    </div>
                  </div>
                  <Button size="sm" onClick={() => selectOrg(m.orgId)}>
                    Open Workspace
                  </Button>
                </div>
              ))}
            </div>
          </Card>
        )}

        {pendingReqs.length > 0 && (
          <Card className="p-5">
            <h3 className="text-sm font-semibold text-slate-900 dark:text-slate-100 mb-3">
              {t(isHindi, 'लंबित अनुरोध', 'Pending Join Requests')}
            </h3>
            <div className="space-y-2">
              {pendingReqs.map((req) => (
                <div
                  key={req.orgId}
                  className="flex items-center justify-between rounded-lg border border-slate-200 dark:border-slate-800 px-3 py-2 text-sm"
                >
                  <div>
                    <span className="font-medium">{req.orgName}</span>{' '}
                    <span className="text-xs text-slate-500">({req.orgCode})</span>
                  </div>
                  <span className="text-xs font-medium text-amber-600 dark:text-amber-400">
                    {req.status.toUpperCase()}
                  </span>
                </div>
              ))}
            </div>
          </Card>
        )}
      </div>

      {/* Create Organisation Modal */}
      <Modal
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        title="Create Organisation & First School"
      >
        <form onSubmit={handleCreateOrg} className="space-y-4">
          {formError && (
            <div className="rounded-lg bg-rose-50 dark:bg-rose-950/40 border border-rose-200 dark:border-rose-900 p-3 text-xs text-rose-700 dark:text-rose-300">
              {formError}
            </div>
          )}
          <Input
            label="Organisation / Trust Name *"
            value={orgName}
            onChange={(e) => setOrgName(e.target.value)}
            placeholder="e.g. Vidya Mandir Trust"
            required
          />
          <div>
            <Input
              label="Unique Organisation Code *"
              value={orgCode}
              onChange={(e) => handleCheckCode(e.target.value)}
              placeholder="e.g. vidya-mandir"
              hint="4–30 lowercase letters, numbers, or hyphens."
              required
            />
            {codeStatus === 'available' && (
              <p className="text-xs text-emerald-600 mt-1 flex items-center gap-1">
                <ShieldCheck className="w-3.5 h-3.5" /> Code is available
              </p>
            )}
            {codeStatus === 'taken' && (
              <p className="text-xs text-rose-600 mt-1">Code is already in use.</p>
            )}
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Contact Mobile"
              value={contactMobile}
              onChange={(e) => setContactMobile(e.target.value)}
              placeholder="9876543210"
            />
            <Input
              label="Contact Email"
              value={contactEmail}
              onChange={(e) => setContactEmail(e.target.value)}
              type="email"
            />
          </div>
          <hr className="border-slate-200 dark:border-slate-800" />
          <Input
            label="First School Name *"
            value={schoolName}
            onChange={(e) => setSchoolName(e.target.value)}
            placeholder="e.g. Vidya Mandir Public School"
            required
          />
          <Input
            label="School Address"
            value={schoolAddress}
            onChange={(e) => setSchoolAddress(e.target.value)}
            placeholder="Main Road, City"
          />
          <div>
            <span className="block text-xs font-medium text-slate-600 dark:text-slate-300 mb-1">
              School Logo (optional, compressed under 140 KB)
            </span>
            <input
              type="file"
              accept="image/*"
              onChange={async (e) => {
                const file = e.target.files?.[0];
                if (file) {
                  const b64 = await fileToCompressedBase64(file);
                  setSchoolLogo(b64);
                }
              }}
              className="text-xs text-slate-500"
            />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setCreateOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" disabled={submitting || codeStatus === 'taken'}>
              {submitting ? 'Creating...' : 'Create & Open'}
            </Button>
          </div>
        </form>
      </Modal>

      {/* Join Organisation Modal */}
      <Modal
        open={joinOpen}
        onClose={() => setJoinOpen(false)}
        title="Join Existing Organisation"
      >
        <div className="space-y-4">
          {formError && (
            <div className="rounded-lg bg-rose-50 dark:bg-rose-950/40 border border-rose-200 dark:border-rose-900 p-3 text-xs text-rose-700 dark:text-rose-300">
              {formError}
            </div>
          )}
          <div className="flex items-end gap-2">
            <Input
              label="Organisation Code"
              value={joinCode}
              onChange={(e) => setJoinCode(sanitizeOrgCode(e.target.value))}
              placeholder="e.g. vidya-mandir"
            />
            <Button type="button" onClick={handleFindOrg}>
              Lookup
            </Button>
          </div>

          {foundOrg && (
            <form onSubmit={handleJoinSubmit} className="space-y-4 pt-2 border-t border-slate-200 dark:border-slate-800">
              <div className="rounded-lg bg-slate-50 dark:bg-slate-900 p-3 text-sm">
                Found: <span className="font-semibold">{foundOrg.name}</span> ({foundOrg.code})
              </div>
              <div className="flex gap-2">
                <Button
                  type="button"
                  size="sm"
                  variant={joinMode === 'REQUEST' ? 'primary' : 'outline'}
                  onClick={() => setJoinMode('REQUEST')}
                >
                  Request Approval
                </Button>
                <Button
                  type="button"
                  size="sm"
                  variant={joinMode === 'INVITE' ? 'primary' : 'outline'}
                  onClick={() => setJoinMode('INVITE')}
                >
                  Redeem 1-Time Invite
                </Button>
              </div>

              {joinMode === 'INVITE' ? (
                <Input
                  label="1-Time Invite Code *"
                  value={inviteCodeInput}
                  onChange={(e) => setInviteCodeInput(e.target.value)}
                  placeholder="Enter exact invite code"
                  required
                />
              ) : (
                <>
                  <Select
                    label="Requested Role"
                    value={joinRole}
                    onChange={(e) => setJoinRole(e.target.value as 'TEACHER' | 'OFFICE_OPERATOR' | 'OTHER')}
                  >
                    <option value="TEACHER">Teacher</option>
                    <option value="OFFICE_OPERATOR">Office Operator</option>
                    <option value="OTHER">Other Staff</option>
                  </Select>
                  <Input
                    label="Mobile Number"
                    value={joinPhone}
                    onChange={(e) => setJoinPhone(e.target.value)}
                    placeholder="9876543210"
                  />
                  <Input
                    label="Note for Owner"
                    value={joinMessage}
                    onChange={(e) => setJoinMessage(e.target.value)}
                    placeholder="Subject / department"
                  />
                </>
              )}

              <div className="flex justify-end gap-2">
                <Button type="button" variant="outline" onClick={() => setJoinOpen(false)}>
                  Cancel
                </Button>
                <Button type="submit" disabled={submitting}>
                  {submitting ? 'Submitting...' : joinMode === 'INVITE' ? 'Redeem & Join' : 'Send Request'}
                </Button>
              </div>
            </form>
          )}
        </div>
      </Modal>
    </div>
  );
};
