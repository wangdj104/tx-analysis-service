import test from 'node:test';
import assert from 'node:assert/strict';
import { observeWorkspaceHeader } from '../src/utils/workspaceHeader.js';

test('reports actual header height after wrapping and stops observing on cleanup', () => {
  let height=90.5, notify, observed, disconnected=false;
  class Observer { constructor(callback){ notify=callback; } observe(element){ observed=element; } disconnect(){ disconnected=true; } }
  const element={getBoundingClientRect:()=>({height})}, values=[];
  const stop=observeWorkspaceHeader(element,value=>values.push(value),{Observer});
  assert.equal(observed,element);
  height=147.2; notify();
  assert.deepEqual(values,[91,148]);
  stop(); assert.equal(disconnected,true);
});

test('clears the offset for guest routes and handles resize without ResizeObserver', () => {
  const values=[]; observeWorkspaceHeader(null,value=>values.push(value));
  assert.deepEqual(values,[0]);
  let handler, removed=false, height=80;
  const target={addEventListener:(event,fn)=>{assert.equal(event,'resize');handler=fn;},removeEventListener:(event,fn)=>{removed=event==='resize'&&fn===handler;}};
  const stop=observeWorkspaceHeader({getBoundingClientRect:()=>({height})},value=>values.push(value),{Observer:null,resizeTarget:target});
  height=120;handler();stop();
  assert.deepEqual(values,[0,80,120]);assert.equal(removed,true);
});
