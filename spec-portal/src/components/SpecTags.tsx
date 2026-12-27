import type { SpecStatus } from '../types/spec';

export function SpecStatusBadge({ status }: { status: SpecStatus }) {
  const cls =
    status === 'Validated'
      ? 'tag tag-validated'
      : status === 'Under Review'
      ? 'tag tag-review'
      : status === 'Implemented'
      ? 'tag tag-implemented'
      : status === 'Tested'
      ? 'tag tag-tested'
      : status === 'Released'
      ? 'tag tag-released'
      : 'tag tag-new';

  return (
    <span className={cls}>
      <span className="tag-dot" aria-hidden="true" />
      <span>{status}</span>
    </span>
  );
}
