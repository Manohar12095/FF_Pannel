/** Row shapes returned by the repository. Times are UTC epoch seconds. */

export interface KeyRow {
  id: number;
  key_hash: string;
  key_prefix: string;
  user_id: number | null;
  enabled: number;
  max_devices: number;
  duration_days: number | null;
  expires_at: number | null;
  first_activated_at: number | null;
  note: string | null;
  created_by: number | null;
  created_at: number;
  updated_at: number;
}

export interface NewKeyRow {
  key_hash: string;
  key_prefix: string;
  user_id: number | null;
  enabled: number;
  max_devices: number;
  duration_days: number | null;
  expires_at: number | null;
  /** Always null on creation; set by the first activation. */
  first_activated_at?: number | null;
  note: string | null;
  created_by: number | null;
  created_at: number;
  updated_at: number;
}

export interface BindingRow {
  id: number;
  key_id: number;
  device_hash: string;
  device_label: string | null;
  first_seen_at: number;
  last_seen_at: number;
}

export interface UserRow {
  id: number;
  display_name: string;
  contact: string | null;
  notes: string | null;
  created_at: number;
}

export interface AdminRow {
  id: number;
  username: string;
  password_hash: string;
  failed_logins: number;
  locked_until: number | null;
  last_login_at: number | null;
  created_at: number;
}

export interface AuditRow {
  id: number;
  admin_id: number | null;
  action: string;
  target_type: string | null;
  target_id: number | null;
  detail: string | null;
  ip: string | null;
  created_at: number;
}

export type KeyStatus = 'ACTIVE' | 'UNUSED' | 'EXPIRED' | 'DISABLED';

export interface KeyListFilter {
  status?: KeyStatus | undefined;
  userId?: number | undefined;
  q?: string | undefined;
  page?: number | undefined;
  pageSize?: number | undefined;
}

export interface KeyListResult {
  rows: KeyRow[];
  total: number;
}

export interface StatusCounts {
  active: number;
  unused: number;
  expired: number;
  disabled: number;
}
