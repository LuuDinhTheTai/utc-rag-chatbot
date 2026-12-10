import { useState } from 'react';
import { query, usePage } from '../api';
import { request } from '../client';
import { Fields, FilterForm, ListStatus, value, type Row } from '../features/shared';
import { permitted, type PermissionGrant } from './model';
import { Confirm, RemoteStatus, useRemote } from './shared';

const labels: Record<string, string> = { GUEST: 'Khách', STUDENT: 'Sinh viên', LECTURER: 'Giảng viên', EDITOR: 'Editor', ADMIN: 'Quản trị viên' };
export default function Administration({ currentId, grants }: { currentId: string; grants: PermissionGrant[] }) {
  const [filters, setFilters] = useState<Record<string, string>>({}); const [selected, select] = useState('');
  const accounts = usePage<Row>(`/admin/accounts?${query(filters)}`);
  return <section className="panel feature-panel"><div className="panel-heading"><h2>Quản trị tài khoản</h2>{selected && <button className="secondary" onClick={() => select('')}>← Danh sách tài khoản</button>}</div><p className="feature-hint">Thay đổi trạng thái hoặc quyền sẽ làm mất hiệu lực phiên hiện tại của tài khoản đó. Hệ thống phải giữ ít nhất một quản trị viên toàn trường đang hoạt động.</p>
    {selected ? <AccountDetail key={selected} id={selected} self={selected === currentId} canManageAccount={permitted(grants, 'ACCOUNT_MANAGE')} canManageRoles={permitted(grants, 'ROLE_ASSIGNMENT_MANAGE')} onChanged={accounts.reload}/> : <><FilterForm fields={[["q", "Email"], ["status", "Trạng thái (ACTIVE / LOCKED)"]]} onApply={setFilters}/>{accounts.data.map(row => <div className="feature-row row-between" key={row.id}><div><h3>{value(row.email)}</h3><p>{value(row.status)}{row.id === currentId && ' · Tài khoản của bạn'}</p></div><button className="secondary" onClick={() => select(row.id)}>Quản lý</button></div>)}<ListStatus state={accounts}/></>}
  </section>;
}
function AccountDetail({ id, self, onChanged, canManageAccount, canManageRoles }: { id: string; self: boolean; onChanged: () => void; canManageAccount: boolean; canManageRoles: boolean }) {
  const state = useRemote<Row>(`/admin/accounts/${id}`);
  const assignments = usePage<Row>(`/admin/accounts/${id}/role-assignments?limit=20`);
  const [role, setRole] = useState('STUDENT');
  const [grant, setGrant] = useState<{ role_code: string } | null>(null);
  const [status, setStatus] = useState<string | null>(null); const [revoke, setRevoke] = useState('');
  const changed = () => { if (self) { window.dispatchEvent(new Event('utc-session-expired')); return; } setGrant(null); setStatus(null); setRevoke(''); state.reload(); assignments.reload(); onChanged(); };
  return <><RemoteStatus state={state}/>{state.data && <><Fields row={state.data} fields={[["email", "Email"], ["status", "Trạng thái"], ["created_at", "Ngày tạo"]]}/>{canManageAccount && !status && <button className="secondary" disabled={!!grant || !!revoke} onClick={() => setStatus(state.data?.status === 'ACTIVE' ? 'LOCKED' : 'ACTIVE')}>{state.data.status === 'ACTIVE' ? 'Khóa tài khoản' : 'Mở khóa tài khoản'}</button>}
    {status && <Confirm title={`${status === 'LOCKED' ? 'Khóa' : 'Mở khóa'} tài khoản ${value(state.data.email)}?`} onCancel={() => setStatus(null)} onConfirm={signal => request(`/admin/accounts/${id}`, { method: 'PATCH', body: { status }, signal })} done={changed}><p>{self ? 'Bạn đang thay đổi chính tài khoản của mình và sẽ cần đăng nhập lại.' : 'Các phiên đăng nhập hiện tại của tài khoản sẽ hết hiệu lực.'}</p></Confirm>}
    <h3 className="staff-section-title">Vai trò đã cấp</h3>{assignments.data.map(row => <div className="feature-row row-between" key={row.id}><div><strong>{labels[value(row.role_code)] ?? value(row.role_code)}</strong></div>{canManageRoles && <button className="text-button danger" disabled={!!grant || !!status || !!revoke} onClick={() => setRevoke(row.id)}>Thu hồi</button>}</div>)}<ListStatus state={assignments}/>
    {revoke && <Revoke key={revoke} id={revoke} accountId={id} email={value(state.data.email)} onCancel={() => setRevoke('')} onChanged={changed}/>}
    {canManageRoles && <form className="feature-filters" onSubmit={event => { event.preventDefault(); setGrant({ role_code: role }); }}><label>Vai trò<select value={role} onChange={event => setRole(event.target.value)}>{Object.entries(labels).map(([code, label]) => <option key={code} value={code}>{label}</option>)}</select></label><button className="primary" disabled={!!grant || !!status || !!revoke}>Cấp vai trò</button></form>}
    {grant && <Confirm title={`Cấp quyền cho ${value(state.data.email)}?`} onCancel={() => setGrant(null)} onConfirm={signal => request(`/admin/accounts/${id}/role-assignments`, { method: 'POST', body: grant, signal })} done={changed}><p>{labels[grant.role_code]}</p>{self && <p>Phiên của bạn sẽ hết hiệu lực sau khi cấp quyền.</p>}</Confirm>}</>}
  </>;
}
function Revoke({ id, accountId, email, onCancel, onChanged }: { id: string; accountId: string; email: string; onCancel: () => void; onChanged: () => void }) {
  const state = useRemote<Row>(`/admin/role-assignments/${id}`);
  return <><RemoteStatus state={state}/>{state.data && <Confirm title={`Thu hồi quyền của ${email}?`} onCancel={onCancel} onConfirm={async signal => { if (value(state.data?.user_id) !== accountId) throw new Error('Quyền không thuộc tài khoản đang xem.'); await request(`/admin/role-assignments/${id}`, { method: 'DELETE', signal }); }} done={onChanged}><p>{labels[value(state.data.role_code)]}</p></Confirm>}</>;
}
