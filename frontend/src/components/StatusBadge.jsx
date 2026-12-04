import React from 'react';

export function StatusBadge({ value }) {
  if (!value) return null;
  const label = String(value).replaceAll('_', ' ');
  return <span className={`badge badge-${value}`}>{label}</span>;
}
