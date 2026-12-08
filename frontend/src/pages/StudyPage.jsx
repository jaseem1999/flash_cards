import { useCallback, useEffect, useState } from 'react';
import { ArrowLeft, CheckCircle2, Eye, RotateCcw } from 'lucide-react';
import { Link, useParams } from 'react-router-dom';
import { api } from '../api/client';
import { EmptyState, ErrorState, LoadingState } from '../components/StateFeedback';

export function StudyPage() {
  const { deckId } = useParams();
  const [deck, setDeck] = useState(null);
  const [queue, setQueue] = useState([]);
  const [revealed, setRevealed] = useState(false);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [completedCount, setCompletedCount] = useState(0);
  const [correctCount, setCorrectCount] = useState(0);

  const loadSession = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [deckData, dueData] = await Promise.all([
        api.getDeck(deckId),
        api.getDueCards(deckId, 0, 100),
      ]);
      setDeck(deckData);
      setQueue(dueData.content || []);
      setRevealed(false);
    } catch (err) {
      setError(err.message || 'Failed to load study session');
    } finally {
      setLoading(false);
    }
  }, [deckId]);

  useEffect(() => {
    loadSession();
  }, [loadSession]);

  const currentCard = queue[0] || null;

  const handleRate = useCallback(
    async (rating) => {
      if (!currentCard || submitting) return;
      setSubmitting(true);
      setError('');
      try {
        await api.submitReview(currentCard.id, rating);
        setCompletedCount((c) => c + 1);
        if (rating === 'GOOD' || rating === 'EASY') {
          setCorrectCount((c) => c + 1);
        }
        setQueue((prev) => prev.slice(1));
        setRevealed(false);
      } catch (err) {
        setError(err.message || 'Failed to submit review');
      } finally {
        setSubmitting(false);
      }
    },
    [currentCard, submitting]
  );

  useEffect(() => {
    const onKeyDown = (e) => {
      if (!currentCard || submitting) return;
      if (e.code === 'Space' && !revealed) {
        e.preventDefault();
        setRevealed(true);
      } else if (revealed) {
        if (e.key === '1') handleRate('AGAIN');
        if (e.key === '2') handleRate('GOOD');
        if (e.key === '3') handleRate('EASY');
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [currentCard, revealed, submitting, handleRate]);

  if (loading) {
    return (
      <div className="container">
        <LoadingState message="Preparing due cards..." />
      </div>
    );
  }

  if (error && !deck) {
    return (
      <div className="container">
        <ErrorState message={error} onRetry={loadSession} />
      </div>
    );
  }

  const totalSession = completedCount + queue.length;
  const progressPercent = totalSession === 0 ? 100 : Math.round((completedCount / totalSession) * 100);

  return (
    <div className="container">
      <div className="study-stage">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 18 }}>
          <Link to={`/decks/${deckId}`} className="btn btn-secondary btn-sm">
            <ArrowLeft size={14} />
            {deck?.name || 'Back to Deck'}
          </Link>
          <span style={{ fontSize: '0.9rem', color: 'var(--text-muted)' }}>
            {queue.length} due remaining · {completedCount} reviewed this session
          </span>
        </div>

        <div className="bar-track" style={{ marginBottom: 20 }}>
          <div className="bar-fill" style={{ width: `${progressPercent}%` }} />
        </div>

        {error && <div className="alert alert-error">{error}</div>}

        {!currentCard && completedCount === 0 && (
          <EmptyState
            title="All caught up!"
            description="There are no cards due for review in this deck today."
            action={
              <Link to={`/decks/${deckId}`} className="btn btn-primary">
                Manage Deck Cards
              </Link>
            }
          />
        )}

        {!currentCard && completedCount > 0 && (
          <div className="panel state-box">
            <CheckCircle2 size={42} color="var(--success)" />
            <h2 style={{ margin: '12px 0 6px', color: 'var(--text)' }}>Session Complete!</h2>
            <p style={{ margin: '0 0 18px' }}>
              You reviewed {completedCount} {completedCount === 1 ? 'card' : 'cards'} with{' '}
              {Math.round((correctCount / completedCount) * 100)}% accuracy.
            </p>
            <div style={{ display: 'flex', justifyContent: 'center', gap: 10 }}>
              <Link to="/stats" className="btn btn-primary">
                View Learning Stats
              </Link>
              <Link to="/decks" className="btn btn-secondary">
                Back to Decks
              </Link>
            </div>
          </div>
        )}

        {currentCard && (
          <div className="study-card">
            <div>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 14 }}>
                <span className="study-face-label">Question (Front)</span>
                <span className="badge badge-box">Leitner Box {currentCard.boxNumber}</span>
              </div>
              <div className="study-text">{currentCard.frontText}</div>
              {currentCard.tags && (
                <div style={{ marginTop: 12, display: 'flex', gap: 6, flexWrap: 'wrap' }}>
                  {currentCard.tags.split(',').map((tag, idx) => (
                    <span key={idx} className="badge badge-tag">
                      {tag.trim()}
                    </span>
                  ))}
                </div>
              )}
            </div>

            {revealed && (
              <div>
                <hr className="study-divider" />
                <div className="study-face-label" style={{ marginBottom: 8 }}>
                  Answer (Back)
                </div>
                <div className="study-text" style={{ fontSize: '1.15rem', fontWeight: 500 }}>
                  {currentCard.backText}
                </div>
              </div>
            )}

            <div>
              {!revealed ? (
                <button
                  type="button"
                  className="btn btn-primary"
                  style={{ width: '100%', padding: '12px 16px' }}
                  onClick={() => setRevealed(true)}
                >
                  <Eye size={18} />
                  Reveal Answer (Space)
                </button>
              ) : (
                <div className="rating-grid">
                  <button
                    type="button"
                    className="rating-btn rating-again"
                    disabled={submitting}
                    onClick={() => handleRate('AGAIN')}
                  >
                    <span>
                      <RotateCcw size={14} style={{ verticalAlign: 'middle', marginRight: 4 }} />
                      Again (1)
                    </span>
                    <span className="rating-interval">
                      Box 1 · {currentCard.nextIntervalDaysByRating?.AGAIN ?? 1}d
                    </span>
                  </button>
                  <button
                    type="button"
                    className="rating-btn rating-good"
                    disabled={submitting}
                    onClick={() => handleRate('GOOD')}
                  >
                    <span>Good (2)</span>
                    <span className="rating-interval">
                      Box {Math.min(currentCard.boxNumber + 1, 4)} ·{' '}
                      {currentCard.nextIntervalDaysByRating?.GOOD ?? 3}d
                    </span>
                  </button>
                  <button
                    type="button"
                    className="rating-btn rating-easy"
                    disabled={submitting}
                    onClick={() => handleRate('EASY')}
                  >
                    <span>Easy (3)</span>
                    <span className="rating-interval">
                      Box {Math.min(currentCard.boxNumber + 2, 4)} ·{' '}
                      {currentCard.nextIntervalDaysByRating?.EASY ?? 7}d
                    </span>
                  </button>
                </div>
              )}
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
