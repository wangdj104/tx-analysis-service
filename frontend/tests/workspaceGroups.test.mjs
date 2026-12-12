import test from 'node:test';
import assert from 'node:assert/strict';
import { groupWorkspaceNavigation } from '../src/utils/workspaceGroups.js';

test('groups authorized entries by route without depending on localized labels', () => {
  const care = { path: '/care', label: 'Home' };
  const user = { path: '/system/user', label: 'Custom team title' };
  const records = { path: '/medical-record', label: 'Custom records title' };
  const notifications = { path: '/settings/notifications', label: 'Alerts settings' };
  const patient = { path: '/system/patient', label: 'People' };
  const menu = { path: '', label: 'Administration', children: [{ path: '/system/role' }] };
  const input = [care, user, records, notifications, patient];
  const grouped = groupWorkspaceNavigation(input, menu);
  assert.deepEqual(grouped.daily, [care, patient]);
  assert.deepEqual(grouped.records, [records]);
  assert.deepEqual(grouped.management, [user, notifications, menu]);
  assert.equal(input.length, 5);
});

test('never duplicates a supplied system group or invents unauthorized entries', () => {
  const system = { path: '', label: 'System', children: [{ path: '/system/user' }] };
  const clone = { ...system };
  assert.deepEqual(groupWorkspaceNavigation([system], clone).management, [system]);
  assert.deepEqual(groupWorkspaceNavigation([], null), { daily: [], records: [], management: [] });
  assert.deepEqual(groupWorkspaceNavigation([{path:'/care'}], null).daily, [{path:'/care'}]);
});

test('preserves exact entries and deep links while hiding the retired dashboard', () => {
  const child = { path:'/health-analysis?tab=nutrition', entryPath:'/health-analysis?tab=nutrition', label:'Food', disabled:true };
  const result = groupWorkspaceNavigation([{path:'/dashboard'}, child], null);
  assert.equal(result.records[0], child);
  assert.equal(result.daily.length, 0);
});

test('care groups preserve every authorized entry and keep custom children', async () => {
  const { careNavigationGroups } = await import('../src/utils/workspaceGroups.js')
  const custom = { children: [{ path:'/custom' }] }
  const medication = { path:'/medication?tab=logs' }
  const groups = careNavigationGroups({ daily:[custom], records:[medication], management:[] }, ['a','b','c','d','e','f'])
  assert.deepEqual(groups.map(group => group.label), ['c','d'])
  assert.deepEqual(groups.flatMap(group => group.items), [medication,custom])
})
