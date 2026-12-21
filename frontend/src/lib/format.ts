export function formatINR(value: number | string | null | undefined): string {
  const num = Number(value ?? 0);
  if (Number.isNaN(num)) return '₹0.00';
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(num);
}

export function formatWeight(grams: number | string | null | undefined): string {
  const num = Number(grams ?? 0);
  return `${num.toFixed(2)} g`;
}

export function formatDate(iso: string | null | undefined): string {
  if (!iso) return '—';
  return new Date(iso).toLocaleDateString('en-IN', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export function statusColor(status: string): string {
  switch (status) {
    case 'CONFIRMED':
    case 'DELIVERED':
    case 'PAID':
    case 'APPROVED':
    case 'SENT':
      return 'bg-emerald-deep/10 text-emerald-deep border-emerald-deep/20';
    case 'SIMULATED_PAID':
    case 'SIMULATED_CAPTURED':
    case 'SIMULATED_SENT':
    case 'SIMULATED_PROCESSED':
    case 'SIMULATED':
      return 'bg-amber-100 text-amber-900 border-amber-300';
    case 'PENDING_PAYMENT':
    case 'PENDING':
    case 'PROCESSING':
    case 'PACKED':
    case 'COD_PENDING':
    case 'SHIPPED':
    case 'IN_TRANSIT':
    case 'OUT_FOR_DELIVERY':
      return 'bg-blue-50 text-blue-900 border-blue-200';
    case 'FLAGGED_FOR_REFUND':
    case 'CANCELLED':
    case 'PAYMENT_FAILED':
    case 'FAILED':
    case 'REJECTED':
    case 'RTO_INITIATED':
    case 'RTO_DELIVERED':
      return 'bg-maroon/10 text-maroon border-maroon/30';
    default:
      return 'bg-silver/40 text-charcoal border-silver';
  }
}
