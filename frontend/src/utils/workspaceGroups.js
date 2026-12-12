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

// 仅整理已授权入口。没有独立路径的自定义菜单和管理员菜单保留原有子项。
export function careNavigationGroups({ daily, records, management }, labels) {
  const groups = labels.map(label => ({ label, items: [] }));
  const indexByPath = new Map([
    ['/care', 0], ['/monitoring', 0], ['/doctor-workspace', 0], ['/nurse-workspace', 0],
    ['/dialysis', 1], ['/dry-weight', 1], ['/medical-record', 1], ['/health-analysis', 1], ['/bp-self-monitor', 1],
    ['/medication', 2], ['/clinical-workbench', 3], ['/care-journey', 3],
    ['/family-health', 4], ['/system/patient', 4], ['/settings/notifications', 4]
  ]);
  for (const [items, fallback] of [[daily, 3], [records, 1], [management, 5]]) {
    for (const item of items) {
      const key = basePath(item.path || item.entryPath);
      groups[indexByPath.get(key) ?? fallback].items.push(item);
    }
  }
  return groups.filter(group => group.items.length);
}
