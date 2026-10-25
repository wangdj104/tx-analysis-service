// Sticky page controls follow the real shell height, including wrapped patient names.
export function observeWorkspaceHeader(element, onHeight, { Observer = globalThis.ResizeObserver, resizeTarget = globalThis.window } = {}) {
  if (!element) { onHeight(0); return () => {}; }
  const measure = () => onHeight(Math.ceil(element.getBoundingClientRect().height));
  measure();
  if (Observer) {
    const observer = new Observer(measure);
    observer.observe(element);
    return () => observer.disconnect();
  }
  resizeTarget?.addEventListener('resize', measure);
  return () => resizeTarget?.removeEventListener('resize', measure);
}
