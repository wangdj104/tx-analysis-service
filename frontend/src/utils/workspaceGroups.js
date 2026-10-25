// Group only entries already supplied by the permission-filtered navigation.
// Route identity stays stable across translations and administrator-defined labels.
const recordPaths = new Set(['/dialysis', '/dry-weight', '/medical-record', '/medication', '/health-analysis']);
const basePath = path => String(path || '').split('?')[0];
const managementPath = path => (path.startsWith('/system/') && path !== '/system/patient') || path === '/settings/notifications';
const groupKey = item => (item.children || []).map(child => child.entryPath || child.path || '').filter(Boolean).sort().join('|');

export function groupWorkspaceNavigation(items = [], systemMenu = null) {
  const daily = [], records = [], management = [];
  for (const item of items) {
    const path = basePath(item.path || item.entryPath);
    if (path === '/dashboard') continue;
    const children = item.children || [];
    if (managementPath(path) || (!path && children.length && children.every(child => managementPath(basePath(child.path || child.entryPath))))) management.push(item);
    else if (recordPaths.has(path)) records.push(item);
    else daily.push(item);
  }
  if (systemMenu?.children?.length && !management.some(item => item === systemMenu || (groupKey(item) && groupKey(item) === groupKey(systemMenu)))) management.push(systemMenu);
  return { daily, records, management };
}
