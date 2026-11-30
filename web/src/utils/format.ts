import dayjs from 'dayjs';

export function formatDateTime(value?: string | null, pattern = 'YYYY-MM-DD HH:mm') {
  if (!value) {
    return '--';
  }
  const parsed = dayjs(value);
  return parsed.isValid() ? parsed.format(pattern) : '--';
}

export function formatCurrency(value?: number | string | null) {
  const amount = Number(value ?? 0);
  if (Number.isNaN(amount)) {
    return '--';
  }
  return new Intl.NumberFormat('zh-CN', {
    style: 'currency',
    currency: 'CNY',
    minimumFractionDigits: 2,
  }).format(amount);
}

export function formatNumber(value?: number | string | null) {
  const amount = Number(value ?? 0);
  if (Number.isNaN(amount)) {
    return '--';
  }
  return new Intl.NumberFormat('zh-CN').format(amount);
}

export function resolveOption(
  options: Array<{ label: string; value: number | string; type?: string }>,
  value?: number | string,
) {
  return options.find((item) => item.value === value) ?? {
    label: String(value ?? '--'),
    value: String(value ?? '--'),
    type: 'info',
  };
}

export function ensureArray<T>(value?: T[] | null) {
  return Array.isArray(value) ? value : [];
}

export function getCoverImage(
  url?: string,
  fallback = 'https://images.unsplash.com/photo-1517248135467-4c7edcad34c4?auto=format&fit=crop&w=900&q=80',
) {
  return url || fallback;
}
