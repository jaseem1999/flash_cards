import { AlertCircle, Inbox, Loader2 } from 'lucide-react';

export function LoadingState({ message = 'Loading...' }) {
  return (
    <div className="panel state-box" role="status">
      <Loader2 size={28} style={{ animation: 'spin 1s linear infinite' }} />
      <p>{message}</p>
    </div>
  );
}

export function ErrorState({ message, onRetry }) {
  return (
    <div className="panel state-box" role="alert">
      <AlertCircle size={28} color="#dc2626" />
      <p style={{ color: '#dc2626', fontWeight: 600 }}>{message}</p>
      {onRetry && (
        <button className="btn btn-secondary btn-sm" onClick={onRetry}>
          Try again
        </button>
      )}
    </div>
  );
}

export function EmptyState({ title, description, action }) {
  return (
    <div className="panel state-box">
      <Inbox size={32} />
      <h3 style={{ margin: '10px 0 4px', color: 'var(--text)' }}>{title}</h3>
      <p style={{ margin: '0 0 16px' }}>{description}</p>
      {action}
    </div>
  );
}
