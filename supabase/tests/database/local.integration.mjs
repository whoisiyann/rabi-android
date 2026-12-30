// Run once on a clean, seeded local stack. Never accepts a remote target.
import { randomBytes, randomUUID as uuid } from 'node:crypto'
import { readFileSync } from 'node:fs'
import { spawnSync, spawn } from 'node:child_process'
import { once } from 'node:events'
import { setTimeout as delay } from 'node:timers/promises'

const origin = 'http://127.0.0.1:54321'
const apikey = process.env.RABI_LOCAL_PUBLISHABLE_KEY
if (!apikey?.startsWith('sb_publishable_'))
  throw Error('Set the local publishable key as described in SETUP.md')
function sql(input) {
  const res = spawnSync(
    'docker',
    [
      'exec',
      '-i',
      'supabase_db_Rabi',
      'psql',
      '-XqAt',
      '-U',
      'postgres',
      '-d',
      'postgres',
      '-v',
      'ON_ERROR_STOP=1',
    ],
    { input, encoding: 'utf8' },
  )
  if (res.status || res.error)
    throw Error('Local SQL check failed: ' + res.stderr.split('\n')[0])
  return res.stdout.trim()
}
async function http(path, token, body, headers = {}, method = 'POST') {
  const response = await fetch(origin + path, {
    method,
    redirect: 'error',
    headers: {
      apikey,
      'Content-Type': 'application/json',
      ...headers,
      ...(token ? { Authorization: 'Bearer ' + token } : {}),
    },
    body: JSON.stringify(body),
  })
  const raw = await response.text()
  return { status: response.status, data: raw && JSON.parse(raw) }
}
async function signup(name) {
  const body = name
    ? { email: 'rabi.' + name + '@example.com', password: randomBytes(32).toString('hex') }
    : {}
  const r = await http('/auth/v1/signup', null, body)
  if (!r.data?.access_token || r.data.user.is_anonymous !== !name)
    throw Error('Local signup failed, HTTP ' + r.status)
  return r.data.access_token
}
if (sql('select count(*) from auth.users') !== '0') throw Error('Requires fresh local db reset')
const identities = []
for (const name of ['admin', 'office', 'staff1', 'staff2', 'staff3', 'staff4', 'patient'])
  identities.push(await signup(name))
const [admin, office, north, east, south, west, permanent] = identities
sql("set rabi.local_test = 'yes';\n" + readFileSync(new URL('../fixtures/local-only.sql.txt',import.meta.url),'utf8'))

let checks = 0
const used = new Set()
function check(ok, label) {
  if (!ok) throw Error('Failed: ' + label)
  checks++
}
async function rpc(token, name, args = {}, expected = 200, message, headers) {
  const { status, data } = await http('/rest/v1/rpc/' + name, token, args, headers)
  const safe = (s) => (/^[A-Z0-9_]+$/.test(s) ? s : '')
  check(
    status === expected && (!message || data?.message === message),
    name +
      ' expected ' +
      expected +
      ' ' +
      (message ?? '') +
      ', got ' +
      status +
      ' ' +
      safe(data?.code) +
      ' ' +
      safe(data?.message),
  )
  if (status === 200) used.add(name)
  return data
}
const id = (i) => '10000000-0000-4000-8000-00000000000' + i
// Separate run on fresh seed. Hold a concurrent retirement open while a real
// API request reads the old version and attempts to commit its snapshot.
if (process.argv.includes('--race')) {
  const one = await signup()
  const p = payload()
  const holder = spawn('docker', [
    'exec',
    'supabase_db_Rabi',
    'psql',
    '-XqAt',
    '-U',
    'postgres',
    '-d',
    'postgres',
    '-v',
    'ON_ERROR_STOP=1',
    '-c',
    "begin; set local application_name='rabi_consent_race'; update private.consent_notices set retired_at=now() where language_code='en'; select pg_sleep(3); commit;",
  ])
  const done = once(holder, 'close')
  let ready = false
  for (let i = 0; i < 15; i++) {
    if (
      sql(
        "select count(*) from pg_stat_activity where application_name='rabi_consent_race' and wait_event='PgSleep'",
      ) === '1'
    ) {
      ready = true
      break
    }
    await delay(50)
  }
  if (!ready) throw Error('could not synchronize')
  const before = Date.now()
  const res = await http(
    '/rest/v1/rpc/submit_referral',
    one,
    { p_payload: p },
    { 'Idempotency-Key': p.requestId },
  )
  const elapsed = Date.now() - before
  const [code] = await done
  if (code !== 0 || elapsed < 500 || res.status !== 409 || res.data?.message !== 'NOTICE_CHANGED')
    throw Error('race failed: ' + res.status + ' after ' + elapsed + ' ms')
  console.log('PASS blocked for ' + elapsed + ' ms, then 409 NOTICE_CHANGED')
  if (
    sql(
      "select count(*) from private.referrals where id::text not like \'50000000-%\';select count(*) from private.daily_queues where clinic_id='" +
        id(2) +
        "'",
    ) !== '0\n0'
  )
    throw Error('leaked ticket after rollback')
  process.exit(0)
}
const fixture = (i) => '50000000-0000-4000-8000-00000000000' + i
const towns = await http(
  '/rest/v1/towns?select=id,display_name&order=display_name.asc',
  null,
  undefined,
  {},
  'GET',
)
check(
  towns.status === 200 && towns.data.length === 48 && towns.data.every((t) => typeof t.id === 'string'),
  'public towns',
)
const sites = (await rpc(null, 'list_centers', { p_search: 'SAMPLE ' })).items
check(sites.every((c) => c.listingStatus === 'VERIFIED'), 'verified directory fixtures')
check(sites.length === 5 && sites.filter((c) => c.eligible).length === 4, 'directory eligibility')
check(
  new Set(sites.filter((c) => c.eligible).map((c) => c.vaccine.status)).size === 4,
  'all vaccine statuses',
)
check((await rpc(null, 'get_center', { p_center_id: id(5) })).eligible === false, 'RHU excluded')
const checker = (await rpc(null, 'get_checker', { p_locale: 'en' }))[0]
check(checker.body.rules.length === 18, 'checker rules')
for (const p_locale of ['en', 'fil']) {
  check((await rpc(null, 'list_guides', { p_locale })).length === 4, 'guides')
  check((await rpc(null, 'list_posts', { p_locale })).length === 4, 'posts')
  check((await rpc(null, 'get_notice', { p_locale })).noticeVersion === 'SAMPLE-v1', 'notice')
}
const [one, two, three, four] = await Promise.all(Array.from({ length: 4 }, () => signup()))
check(
  (await http('/rest/v1/towns?select=id,display_name&order=display_name.asc', one, undefined, {}, 'GET')).data
    .length === 48,
  'authenticated towns',
)
const change = await http(
  '/auth/v1/user',
  one,
  { data: { role: 'ADMIN', center_id: id(1), is_anonymous: false } },
  {},
  'PUT',
)
check(change.status === 200, 'user may set untrusted metadata')
await rpc(one, 'my_portal', {}, 403, 'FORBIDDEN')
await rpc(permanent, 'my_portal', {}, 403, 'FORBIDDEN')
await rpc(null, 'staff_queue', {}, 401)
check((await rpc(north, 'my_portal')).role === 'STAFF', 'staff assignment')
const cases = await rpc(north, 'staff_queue', { p_active_only: false })
check(new Set(cases.items.map((x) => x.state)).size === 7, 'every state')
check((await rpc(east, 'staff_queue')).total === 0, 'other clinic queue')
await rpc(east, 'staff_case', { p_referral_id: fixture(1) }, 404, 'NOT_FOUND')
await rpc(
  east,
  'staff_update_center',
  { p_center_id: id(1), p_expected_version: 2, p_phone: '000-99' },
  403,
  'FORBIDDEN',
)
await rpc(
  east,
  'staff_report_vaccine',
  { p_center_id: id(1), p_expected_version: 2, p_status: 'LIMITED' },
  403,
  'FORBIDDEN',
)
const centerEdit = {
  p_center_id: id(1),
  p_expected_version: 2,
  p_name: 'SAMPLE Edited',
  p_type: 'ABTC',
  p_town_id: '0105518000',
  p_address: 'SAMPLE Road',
  p_phone: '000-123',
  p_hours: sites[0].hours,
  p_accreditation: 'SAMPLE Edited',
  p_registry_ref: 'SAMPLE-RABI-1',
}
await rpc(north, 'save_center', centerEdit, 403, 'FORBIDDEN')
await rpc(
  north,
  'staff_update_center',
  { p_center_id: id(1), p_expected_version: 2, p_name: 'Edited', p_accreditation: 'Edited' },
  404,
)
const account = {
  p_email: 'rabi.staff4@example.com',
  p_name: 'SAMPLE Staff 4',
  p_center_id: id(4),
  p_active: false,
  p_expected_version: 1,
}
for (const who of [one, west, office]) await rpc(who, 'manage_staff', account, 403, 'FORBIDDEN')
for (const who of [admin, office]) {
  await rpc(who, 'staff_case', { p_referral_id: fixture(1) }, 403, 'FORBIDDEN')
  await rpc(who, 'staff_queue', {}, 403, 'FORBIDDEN')
  await rpc(
    who,
    'staff_handoff',
    { p_referral_id: fixture(1), p_expected_version: 1, p_purpose: 'PRINT' },
    403,
    'FORBIDDEN',
  )
}
console.log('PASS signed-out directory, multilingual releases, role and assignment boundaries')

function payload() {
  const time = new Date().toISOString()
  return {
    payloadVersion: 1,
    requestId: uuid(),
    incidentId: uuid(),
    centerId: id(2),
    centerNameAtSend: 'SAMPLE East ABTC',
    summary: {
      summaryId: uuid(),
      revision: 1,
      locale: 'en',
      confirmedAt: time,
      reviewedText: 'SAMPLE case',
      confirmedFacts: {
        animal: 'DOG',
        contact: 'BITE',
        affectedAreas: ['RIGHT_FOREARM'],
        washing: 'UNKNOWN',
        timePrecision: 'UNKNOWN',
      },
    },
    patient: {
      fullName: 'SAMPLE Person',
      ageYears: 24,
      mobile: '0900 000 0000',
      barangay: 'SAMPLE Village',
      townId: '0105518000',
    },
    consent: {
      noticeVersion: 'SAMPLE-v1',
      language: 'en',
      action: 'SHARE_WITH_CENTER',
      actorRole: 'SELF',
      acceptedAt: time,
    },
  }
}
function submit(token, p, status, msg) {
  return rpc(token, 'submit_referral', { p_payload: p }, status, msg, { 'Idempotency-Key': p.requestId })
}
const sample = payload()
await rpc(one, 'submit_referral', { p_payload: sample }, 422, 'INVALID_REQUEST_ID')
await submit(admin, sample, 403, 'PATIENT_REQUIRED')
await submit(one, { ...sample, consent: undefined }, 422, 'INVALID_PAYLOAD')
await submit(one, { ...sample, consent: { ...sample.consent, action: 'NO' } }, 422, 'CONSENT_REQUIRED')
await submit(one, { ...sample, consent: { ...sample.consent, noticeVersion: 'old' } }, 409, 'NOTICE_CHANGED')
await submit(
  one,
  { ...sample, centerId: id(5), centerNameAtSend: 'SAMPLE Community RHU' },
  409,
  'CENTER_UNAVAILABLE',
)
await submit(one, { ...sample, patient: { ...sample.patient, ageYears: 12 } }, 422, 'INVALID_GUARDIAN')
await submit(one, { ...sample, patient: { ...sample.patient, mobile: '123' } }, 422, 'INVALID_MOBILE')
await submit(one, { ...sample, patient: { ...sample.patient, townId: 'invalid' } }, 422, 'INVALID_PATIENT')
await submit(one, { ...sample, patient: { ...sample.patient, ageYears: 121 } }, 422, 'INVALID_PATIENT')
await submit(one, { ...sample, patient: { ...sample.patient, fullName: '123' } }, 422, 'INVALID_PATIENT')
await submit(
  one,
  { ...sample, guardian: { fullName: 'SAMPLE A', relationship: 'Parent' } },
  422,
  'INVALID_GUARDIAN',
)
await submit(
  one,
  {
    ...sample,
    summary: { ...sample.summary, confirmedFacts: { ...sample.summary.confirmedFacts, latitude: 1 } },
  },
  422,
  'INVALID_FACTS',
)
const edu = payload()
edu.summary.confirmedFacts.contact = 'MINOR_SCRATCH'
edu.summary.confirmedFacts.affectedAreas = ['HEAD_NECK']
edu.summary.educationalResult = { category: 'II', ruleVersionId: checker.versionId }
await submit(one, edu, 422, 'INVALID_EDUCATIONAL_RESULT')
edu.summary.educationalResult.category = 'III'
for (const [skin, affectedAreas] of [
  ['BROKEN', ['LEFT_HAND', 'HEAD_NECK']],
  ['BROKEN', ['UNKNOWN']],
  ['MUCOSAL', ['LEFT_HAND']],
  ['BROKEN', ['MOUTH']],
]) {
  const ambiguous = structuredClone(edu)
  Object.assign(ambiguous.summary.confirmedFacts, { contact: 'LICK', skin, affectedAreas })
  await submit(one, ambiguous, 422, 'INVALID_EDUCATIONAL_RESULT')
}
const child = payload()
child.patient.ageYears = 9
child.guardian = { fullName: 'SAMPLE Guardian', relationship: 'Parent' }
child.consent.actorRole = 'GUARDIAN'
// A failure *after* counter allocation must roll back both counter and parent.
sql(`create function private.test_failure() returns trigger language plpgsql as $$
    begin raise check_violation; end $$;
    create trigger simulated_failure before insert on private.referral_details
    for each row execute function private.test_failure();`)
try {
  await submit(one, sample, 422, 'INVALID_PAYLOAD')
} finally {
  sql('drop trigger simulated_failure on private.referral_details; drop function private.test_failure()')
}
check(sql('select count(*) from private.referrals where id::text not like \'50000000-%\'') === '0', 'no failed parent')
check(
  sql("select count(*) from private.daily_queues where clinic_id='" + id(2) + "'") === '0',
  'failed submissions do not allocate',
)
const submissions = [
  [one, sample],
  [two, child],
  [three, edu],
  [four, payload()],
  [one, payload()],
  [two, payload()],
  [three, payload()],
  [four, payload()],
]
const results = await Promise.all(
  [...submissions, [one, sample], [one, sample]].map(([token, p]) => submit(token, p)),
)
check(results.filter((x) => x.created).length === 8, 'only eight new')
check(
  results[0].receipt.referralId === results[8].receipt.referralId &&
    results[8].receipt.referralId === results[9].receipt.referralId,
  'concurrent retry',
)
const rows = results
  .slice(0, 8)
  .map(({ receipt: r }, i) => ({ ...r, token: submissions[i][0] }))
  .sort((a, b) => a.position - b.position)
check(
  rows.every(
    (r, i) => r.position === i + 1 && r.ticket === 'A-0' + (i + 1) && r.version === 1 && r.status === 'SENT',
  ),
  'atomic queue order',
)
const receipt = (token, r) => rpc(token, 'get_receipt', { p_referral_id: r.referralId })
const owned = results[0].receipt
await rpc(two, 'get_receipt', { p_referral_id: owned.referralId }, 404, 'NOT_FOUND')
await rpc(admin, 'get_receipt', { p_referral_id: owned.referralId }, 403, 'PATIENT_REQUIRED')
check(
  (await rpc(two, 'lookup_referral', { p_request_id: sample.requestId })).result === 'NOT_FOUND',
  'cross-owner lookup',
)
check(
  (await rpc(one, 'lookup_referral', { p_request_id: sample.requestId })).result === 'FOUND',
  'owner lookup',
)
await submit(
  one,
  { ...sample, patient: { ...sample.patient, fullName: 'SAMPLE Changed' } },
  409,
  'REQUEST_CONFLICT',
)
await submit(one, { ...sample, requestId: uuid() }, 409, 'ACTIVE_INCIDENT')
await submit(one, payload())
await submit(one, payload(), 429, 'SUBMISSION_LIMIT')
check(!(await submit(one, sample)).created, 'idempotency before caps')
console.log('PASS consent, validation, retry, caps, owner isolation, 10 concurrent calls / 8 unique tickets')

const event = (token, r, p_action, p_evidence = {}, status = 200, msg, p_action_id = uuid()) =>
  rpc(
    token,
    'staff_event',
    { p_referral_id: r.referralId, p_action_id, p_action, p_evidence, p_expected_version: r.version },
    status,
    msg,
  )
const [first, second] = rows
await event(north, first, 'RECEIVE', {}, 404, 'NOT_FOUND')
await event(east, first, 'CALL', {}, 409, 'INVALID_TRANSITION')
await event(east, first, 'DECLINE', { reason: 'NO_SHOW' }, 409, 'NO_SHOW_TOO_EARLY')
const key = uuid()
await event(east, first, 'RECEIVE', {}, 200, null, key)
check((await event(east, first, 'RECEIVE', {}, 200, null, key)).replayed, 'event retry')
await event(east, first, 'DECLINE', { reason: 'DUPLICATE' }, 409, 'ACTION_CONFLICT', key)
await event(east, first, 'ARRIVE', { identityChecked: true }, 412, 'STALE_VERSION')
first.version++
await event(east, first, 'ARRIVE', {}, 422, 'VERIFY_IDENTITY')
const minor = { referralId: fixture(2), version: 2 }
await event(north, minor, 'ARRIVE', { identityChecked: true }, 422, 'VERIFY_IDENTITY')
await event(north, minor, 'ARRIVE', { identityChecked: true, guardianChecked: true })
await event(north, { referralId: fixture(1), version: 1 }, 'DECLINE', { reason: 'NO_SHOW' })
check(
  (await rpc(north, 'staff_case', { p_referral_id: minor.referralId })).version === 4,
  'prior-day removal increments later version',
)
const caseView = await rpc(east, 'staff_case', { p_referral_id: first.referralId })
check(caseView.mobile !== '09000000000' && caseView.reviewedText === 'SAMPLE case', 'masked case')
const handoff = { p_referral_id: first.referralId, p_expected_version: 2 }
check(
  (await rpc(east, 'staff_handoff', { ...handoff, p_purpose: 'CONTACT' })).mobile === '09000000000',
  'audited contact',
)
check(
  !('mobile' in (await rpc(east, 'staff_handoff', { ...handoff, p_purpose: 'PRINT' }))),
  'print projection',
)
for (const action of ['ARRIVE', 'CALL', 'START_SERVICE', 'CLOSE']) {
  await event(
    east,
    first,
    action,
    action === 'ARRIVE' ? { identityChecked: true, guardianChecked: true } : {},
  )
  const current = await receipt(first.token, first)
  check(
    current.version === ++first.version &&
      current.ticket === first.ticket &&
      current.status === (action === 'CLOSE' ? 'CLOSED' : 'ARRIVED'),
    'mobile state and version ' + action,
  )
}
for (const next of rows.slice(1)) {
  const current = await receipt(next.token, next)
  check(
    current.version === 2 && current.position === next.position - 1 && current.ticket === next.ticket,
    'position-only revision',
  )
}
await event(east, second, 'RECEIVE', {}, 412, 'STALE_VERSION')
await event(east, { ...second, version: 2 }, 'DECLINE', { reason: 'IDENTITY_UNVERIFIED' })
const declined = await receipt(second.token, second)
check(
  declined.status === 'NOT_CONFIRMED' &&
    declined.position === null &&
    !JSON.stringify(declined).includes('IDENTITY_UNVERIFIED'),
  'private decline',
)
check((await rpc(east, 'staff_activity')).length === 9, 'latest activity')
for (const who of [admin, office]) {
  const counts = await rpc(who, 'referral_counts', { p_day: first.clinicDate, p_center_id: id(2) })
  check(
    counts.reduce((sum, c) => sum + c.count, 0) === 9 &&
      counts.every((c) => Object.keys(c).sort().join(',') === 'center_id,clinic_date,count,status'),
    'aggregate only',
  )
}
await rpc(east, 'referral_counts', { p_day: first.clinicDate }, 403, 'FORBIDDEN')
check(
  sql("select count(*) from private.activity_logs where action in ('CONTACT','PRINT')") === '2',
  'audited handoffs',
)
check(
  sql("select count(*) from private.queue_history where reason_code='NO_SHOW'") === '1',
  'manual decline logged',
)
sql(`do $guard$ begin
  begin update private.referral_details set incident_summary='Changed';
    raise exception 'mutable snapshot'; exception when sqlstate 'PT409' then null; end;
  begin update private.referrals set ticket_number=999, version=version+1 where ended_at is null;
    raise exception 'mutable ticket'; exception when sqlstate 'PT409' then null; end;
  begin update private.consent_notices set body='Changed';
    raise exception 'mutable notice'; exception when sqlstate 'PT409' then null; end;
  begin update private.queue_history set action='Changed';
    raise exception 'mutable history'; exception when sqlstate 'PT409' then null; end;
end $guard$;`)
console.log(
  'PASS state machine, prior-day NO_SHOW, position versions, masking, history and aggregate isolation',
)

for (const [p_status, p_note] of [
  ['AVAILABLE', 'NO_CURRENT_REPORT'],
  ['LIMITED', 'CHECK_ALTERNATIVES'],
  ['OUT_OF_STOCK', 'CALL_FIRST'],
  ['UNKNOWN', 'SUPPLY_CONFIRMED'],
]) {
  await rpc(
    south,
    'staff_report_vaccine',
    {
      p_center_id: id(3),
      p_expected_version: 2,
      p_status,
      p_note,
    },
    422,
    'INVALID_REPORT',
  )
}
check(
  (await rpc(null, 'get_center', { p_center_id: id(3) })).version === 2,
  'invalid note rolls back clinic change',
)
await rpc(south, 'staff_update_center', { p_center_id: id(3), p_expected_version: 2, p_phone: '000-888' })
await rpc(
  south,
  'staff_report_vaccine',
  { p_center_id: id(3), p_expected_version: 2, p_status: 'LIMITED' },
  412,
  'STALE_VERSION',
)
await rpc(south, 'staff_report_vaccine', {
  p_center_id: id(3),
  p_expected_version: 3,
  p_status: 'AVAILABLE',
  p_note: 'SUPPLY_CONFIRMED',
})
check(
  (await rpc(null, 'get_center', { p_center_id: id(3) })).vaccine.status === 'AVAILABLE',
  'staff report visible',
)
// Simulate a dashboard ban with a still-valid JWT on this disposable stack only.
const westUser = (await rpc(west, 'my_portal')).user_id
const officeUser = (await rpc(office, 'my_portal')).user_id
const setBan = (userId, on) =>
  sql(
    'update auth.users set banned_until=' +
      (on ? "now()+interval '1 hour'" : 'null') +
      " where id='" +
      userId +
      "'",
  )
setBan(officeUser, true)
await rpc(office, 'referral_counts', { p_day: first.clinicDate }, 403, 'FORBIDDEN')
await rpc(office, 'directory_admin', {}, 403, 'FORBIDDEN')
setBan(officeUser, false)
setBan(westUser, true)
await rpc(west, 'staff_queue', {}, 403, 'FORBIDDEN')
check(!(await rpc(null, 'get_center', { p_center_id: id(4) })).eligible, 'banned last worker blocks intake')
check(
  (await rpc(admin, 'directory_admin')).find((c) => c.id === id(4)).staff_count === 0,
  'no available Staff',
)
await rpc(
  admin,
  'set_center_access',
  {
    p_center_id: id(4),
    p_expected_version: 2,
    p_active: true,
    p_published: true,
    p_participating: true,
    p_accepting: true,
  },
  409,
  'STAFF_REQUIRED',
)
await rpc(admin, 'manage_staff', { ...account, p_email: westUser })
await rpc(
  admin,
  'manage_staff',
  { ...account, p_email: westUser, p_expected_version: 2, p_active: true },
  422,
  'INVALID_ACCOUNT',
)
setBan(westUser, false)
await rpc(west, 'staff_queue', {}, 403, 'FORBIDDEN')
check(!(await rpc(null, 'get_center', { p_center_id: id(4) })).eligible, 'last staff disabled')
await rpc(admin, 'manage_staff', { ...account, p_active: true, p_expected_version: 2 })
check((await rpc(west, 'my_portal')).active, 're-enabled')
check((await rpc(admin, 'staff_accounts')).length === 4, 'staff list')
check((await rpc(office, 'directory_admin')).length === 5, 'admin list')
check((await rpc(office, 'town_coverage')).length === 48, 'coverage')
const created = await rpc(office, 'save_center', {
  ...centerEdit,
  p_center_id: null,
  p_expected_version: 0,
  p_registry_ref: 'TEST-UNPUBLISHED',
})
await rpc(admin, 'verify_center', { p_center_id: created.id, p_expected_version: 1 })
const access = {
  p_center_id: created.id,
  p_expected_version: 2,
  p_active: true,
  p_published: true,
  p_participating: true,
  p_accepting: true,
}
await rpc(admin, 'set_center_access', access, 409, 'STAFF_REQUIRED')
await rpc(admin, 'set_center_access', { ...access, p_accepting: false })
check(!(await rpc(null, 'get_center', { p_center_id: created.id })).eligible, 'participation insufficient')
check((await rpc(office, 'admin_activity')).length > 0, 'admin activity')

const guide = (await rpc(office, 'content_admin')).find((v) => v.kind === 'GUIDE' && v.locale === 'en')
const draft = {
  p_item_id: guide.item_id,
  p_expected_version: guide.item_version,
  p_kind: guide.kind,
  p_topic: guide.topic,
  p_locale: 'en',
  p_title: guide.title,
  p_body: guide.body,
  p_sources: [],
}
const save = await rpc(office, 'save_content', draft)
const release = (v) => ({
  p_version_id: v.versionId,
  p_expected_version: v.version,
  p_item_version: v.itemVersion,
  p_reviewer_name: 'Local QA reviewer',
  p_review_date: first.clinicDate,
})
await rpc(admin, 'publish_content', release(save), 422, 'INVALID_RELEASE')
const next = await rpc(office, 'save_content', {
  ...draft,
  p_expected_version: save.itemVersion,
  p_sources: guide.sources,
})
await rpc(office, 'publish_content', { ...release(next), p_reviewer_name: '' }, 422, 'INVALID_RELEASE')
const published = await rpc(admin, 'publish_content', release(next))
await rpc(office, 'archive_content', {
  p_version_id: next.versionId,
  p_expected_version: published.version,
  p_item_version: published.itemVersion,
})
check(
  (await rpc(null, 'list_guides', { p_locale: 'en' })).length === 3 &&
    (await rpc(null, 'list_posts', { p_locale: 'en' })).length === 3,
  'withdrawn guide hides post',
)
const more = await rpc(office, 'content_admin')
for (const kind of ['GUIDE', 'RULE_SET']) {
  const original = more.find((v) => v.kind === kind && v.locale === 'fil' && v.state === 'PUBLISHED')
  const invalid =
    kind === 'GUIDE'
      ? [{ items: [null] }, { items: [{ kind: 'test', instruction: ' ' }] }]
      : [
          { ...original.body, rules: [{}] },
          { ...original.body, rules: [original.body.rules[0], original.body.rules[0]] },
          { ...original.body, messages: { UNKNOWN: 'Test' } },
        ]
  let version = original.item_version
  for (const p_body of invalid) {
    const v = await rpc(office, 'save_content', {
      ...draft,
      p_kind: kind,
      p_item_id: original.item_id,
      p_topic: original.topic,
      p_locale: 'fil',
      p_title: original.title,
      p_body,
      p_sources: original.sources,
      p_expected_version: version,
    })
    await rpc(office, 'publish_content', release(v), 422, 'INVALID_RELEASE')
    version = v.itemVersion
  }
  const feed = await rpc(null, kind === 'GUIDE' ? 'list_guides' : 'get_checker', { p_locale: 'fil' })
  check(
    feed.some((v) => v.versionId === original.id),
    'failed publish preserves previous ' + kind,
  )
}
check(sql('select count(*) from private.referrals') === '16', 'referral count after rejected writes')
// Follow-ups use a separate clinic and owner. Exercise age boundaries and the hourly limit.
const guardian = await signup()
const southPayload = () => ({ ...payload(), centerId: id(3), centerNameAtSend: 'SAMPLE South ABTC' })
for (const age of [0, 17, 18]) {
  const p = southPayload()
  p.patient.ageYears = age
  p.patient.fullName = 'SAMPLE Niño'
  if (age < 18) {
    p.consent.actorRole = 'GUARDIAN'
    p.guardian = { fullName: 'SAMPLE Caregiver' }
    await submit(guardian, p, 422, 'INVALID_GUARDIAN')
    p.guardian.relationship = 'Parent'
  }
  const r = (await submit(guardian, p)).receipt
  check(r.ticket === 'A-0' + ([0, 17, 18].indexOf(age) + 1), 'independent clinic numbering')
  await event(south, r, 'RECEIVE')
  const received = { ...r, version: 2 }
  await rpc(south, 'staff_handoff', {
    p_purpose: 'MISMATCH',
    p_referral_id: r.referralId,
    p_expected_version: 2,
  })
  check((await receipt(guardian, r)).status === 'RECEIVED', 'mismatch is inert')
  await event(south, received, 'DECLINE', { reason: 'DUPLICATE' })
}
sql('update private.referral_limits set max_per_hour=3')
try {
  await submit(guardian, southPayload(), 429, 'SUBMISSION_LIMIT')
} finally {
  sql('update private.referral_limits set max_per_hour=5')
}
sql(
  "update private.vaccine_reports set reported_at=now()-interval '2 days',expires_at=now()-interval '1 day' where clinic_id='" +
    id(3) +
    "'",
)
const stale = (await rpc(null, 'get_center', { p_center_id: id(3) })).vaccine
check(
  stale.status === 'UNKNOWN' && stale.note === null && stale.isStale,
  'expired report masks old availability',
)
check(used.size === 30, 'all public RPCs covered')
console.log('PASS account controls, publication, immutable records')
console.log('PASS ' + checks + ' checks across ' + used.size + ' RPCs')
