import { useCallback, useEffect, useState } from 'react';
import { api } from '../api/client';
import { ErrorState, LoadingState } from '../components/StateFeedback';

export function StatsPage() {
  const [decks, setDecks] = useState([]);
  const [selectedDeckId, setSelectedDeckId] = useState('');
  const [days, setDays] = useState(14);
  const [stats, setStats] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadStats = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [decksRes, statsRes] = await Promise.all([
        api.listDecks(0, 100),
        api.getStats(selectedDeckId, days),
      ]);
      setDecks(decksRes.content || []);
      setStats(statsRes);
    } catch (err) {
      setError(err.message || 'Failed to load statistics');
    } finally {
      setLoading(false);
    }
  }, [selectedDeckId, days]);

  useEffect(() => {
    loadStats();
  }, [loadStats]);

  if (loading && !stats) {
    return (
      <div className="container">
        <LoadingState message="Calculating learning statistics..." />
      </div>
    );
  }

  if (error && !stats) {
    return (
      <div className="container">
        <ErrorState message={error} onRetry={loadStats} />
      </div>
    );
  }

  const maxDailyReviews = Math.max(1, ...(stats?.dailyReviews?.map((d) => d.reviewedCount) || [1]));

  return (
    <div className="container">
      <div className="page-header">
        <div>
          <h1 className="page-title">Learning Statistics</h1>
          <p className="page-subtitle">
            Track cards reviewed per day, review accuracy, study streak, and Leitner box distribution.
          </p>
        </div>

        <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
          <select
            className="form-control"
            style={{ width: 'auto', minWidth: 180 }}
            value={selectedDeckId}
            onChange={(e) => setSelectedDeckId(e.target.value)}
            aria-label="Filter stats by deck"
          >
            <option value="">All Decks</option>
            {decks.map((d) => (
              <option key={d.id} value={d.id}>
                {d.name}
              </option>
            ))}
          </select>

          <select
            className="form-control"
            style={{ width: 'auto' }}
            value={days}
            onChange={(e) => setDays(Number(e.target.value))}
            aria-label="Select time range"
          >
            <option value={7}>Last 7 days</option>
            <option value={14}>Last 14 days</option>
            <option value={30}>Last 30 days</option>
          </select>
        </div>
      </div>

      {error && <div className="alert alert-error">{error}</div>}

      <div className="grid-stats">
        <div className="stat-card">
          <div className="stat-label">Total Reviews</div>
          <div className="stat-value">{stats?.totalReviews ?? 0}</div>
          <div className="stat-helper">{stats?.correctReviews ?? 0} rated Good or Easy</div>
        </div>
        <div className="stat-card">
          <div className="stat-label">Accuracy</div>
          <div className="stat-value">{stats?.overallAccuracyPercent ?? 0}%</div>
          <div className="stat-helper">Good + Easy out of all reviews</div>
        </div>
        <div className="stat-card">
          <div className="stat-label">Due Today / Total</div>
          <div className="stat-value">
            {stats?.dueTodayCards ?? 0} / {stats?.totalCards ?? 0}
          </div>
          <div className="stat-helper">Cards ready for study</div>
        </div>
        <div className="stat-card">
          <div className="stat-label">Study Streak</div>
          <div className="stat-value">{stats?.currentStreakDays ?? 0}d</div>
          <div className="stat-helper">Consecutive active days</div>
        </div>
      </div>

      <div className="panel" style={{ marginBottom: 22 }}>
        <h2 style={{ marginTop: 0, fontSize: '1.1rem' }}>Cards in Each Leitner Box</h2>
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: 14 }}>
          {stats?.cardsPerBox?.map((box) => {
            const pct = stats.totalCards > 0 ? Math.round((box.cardCount / stats.totalCards) * 100) : 0;
            return (
              <div
                key={box.boxNumber}
                style={{
                  border: '1px solid var(--border)',
                  borderRadius: 10,
                  padding: 14,
                  background: 'var(--bg)',
                }}
              >
                <div style={{ display: 'flex', justifyContent: 'space-between', fontWeight: 600 }}>
                  <span>Box {box.boxNumber}</span>
                  <span style={{ color: 'var(--text-muted)', fontSize: '0.85rem' }}>
                    {box.intervalDays}d interval
                  </span>
                </div>
                <div style={{ fontSize: '1.5rem', fontWeight: 700, margin: '8px 0 6px' }}>
                  {box.cardCount}
                </div>
                <div className="bar-track">
                  <div className="bar-fill" style={{ width: `${pct}%` }} />
                </div>
              </div>
            );
          })}
        </div>
      </div>

      <div className="panel">
        <h2 style={{ marginTop: 0, fontSize: '1.1rem' }}>Cards Reviewed Per Day</h2>
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Date</th>
                <th>Reviewed</th>
                <th>Correct (Good / Easy)</th>
                <th>Accuracy</th>
                <th style={{ width: '35%' }}>Volume</th>
              </tr>
            </thead>
            <tbody>
              {[...(stats?.dailyReviews || [])].reverse().map((day) => (
                <tr key={day.date}>
                  <td>{day.date}</td>
                  <td style={{ fontWeight: 600 }}>{day.reviewedCount}</td>
                  <td>{day.correctCount}</td>
                  <td>{day.reviewedCount > 0 ? `${day.accuracyPercent}%` : '—'}</td>
                  <td>
                    <div className="bar-track">
                      <div
                        className="bar-fill"
                        style={{ width: `${Math.round((day.reviewedCount / maxDailyReviews) * 100)}%` }}
                      />
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
