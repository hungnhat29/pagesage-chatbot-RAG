/** Ba chấm nhịp nhẹ khi chờ (DESIGN.md v2: chuyển động mượt, không spinner nặng). */
export function Loader({ testId }: { testId?: string }) {
  return (
    <span className="loader-dots" aria-hidden={testId ? undefined : true} data-testid={testId}>
      <span />
      <span />
      <span />
    </span>
  );
}
