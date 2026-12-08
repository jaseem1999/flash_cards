import { useEffect, useState } from 'react';
import { api } from '../api/client';
import { ErrorState, LoadingState } from '../components/StateFeedback';

export function AdminPage() {
  const [overview, setOverview] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const data = await api.getAdminOverview();
      setOverview(data);
    } catch (err) {
      setError(err.message || 'Failed to load admin overview');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  return (
    <div className="container">
      <div className="page-header">
        <div>
          <h1 className="page-title">Admin Overview</h1>
          <p className="page-subtitle">System-wide counts (enforced server-side via ROLE_ADMIN).</p>
        </div>
      </div>

      {loading && <LoadingState message="Loading admin metrics..." />}
      {!loading && error && <ErrorState message={error} onRetry={load} />}
      {!loading && !error && overview && (
        <div className="grid-stats">
          <div className="stat-card">
            <div className="stat-label">Registered Users</div>
            <div className="stat-value">{overview.totalUsers}</div>
          </div>
          <div className="stat-card">
            <div className="stat-label">Total Decks</div>
            <div className="stat-value">{overview.totalDecks}</div>
          </div>
          <div className="stat-card">
            <div className="stat-label">Total Flashcards</div>
            <div className="stat-value">{overview.totalCards}</div>
          </div>
          <div className="stat-card">
            <div className="stat-label">Total Reviews Logged</div>
            <div className="stat-value">{overview.totalReviews}</div>
          </div>
        </div>
      )}
    </div>
  );
}
