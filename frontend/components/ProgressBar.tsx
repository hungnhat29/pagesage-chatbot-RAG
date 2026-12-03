/** Thanh tiến độ dải giấy (progress-track / progress-fill trong DESIGN.md). */
export function ProgressBar({ value, label, testId }: { value: number; label: string; testId?: string }) {
  const v = Math.max(0, Math.min(100, Math.round(value)));
  return (
    <div
      role="progressbar"
      aria-label={label}
      aria-valuemin={0}
      aria-valuemax={100}
      aria-valuenow={v}
      data-testid={testId}
      className="progress-track w-full"
    >
      <div data-testid="progress-fill" className="progress-fill" style={{ width: `${v}%` }} />
    </div>
  );
}
