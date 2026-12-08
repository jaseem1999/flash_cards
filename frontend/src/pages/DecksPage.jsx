import { useCallback, useEffect, useState } from 'react';
import { BookOpen, Edit3, FolderOpen, Play, Plus, Trash2 } from 'lucide-react';
import { Link } from 'react-router-dom';
import { api } from '../api/client';
import { DeckModal } from '../components/DeckModal';
import { EmptyState, ErrorState, LoadingState } from '../components/StateFeedback';

export function DecksPage() {
  const [decksPage, setDecksPage] = useState(null);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [modalDeck, setModalDeck] = useState(undefined);

  const loadDecks = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await api.listDecks(page, 12);
      setDecksPage(data);
    } catch (err) {
      setError(err.message || 'Failed to load decks');
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    loadDecks();
  }, [loadDecks]);

  const handleSave = async (payload) => {
    if (modalDeck) {
      await api.updateDeck(modalDeck.id, payload);
    } else {
      await api.createDeck(payload);
    }
    setModalDeck(undefined);
    await loadDecks();
  };

  const handleDelete = async (deck) => {
    if (!window.confirm(`Delete deck "${deck.name}" and all ${deck.totalCards} cards?`)) {
      return;
    }
    try {
      await api.deleteDeck(deck.id);
      await loadDecks();
    } catch (err) {
      setError(err.message || 'Could not delete deck');
    }
  };

  return (
    <div className="container">
      <div className="page-header">
        <div>
          <h1 className="page-title">Your Decks</h1>
          <p className="page-subtitle">
            Review cards due today using the 4-box Leitner schedule (1, 3, 7, and 14 days).
          </p>
        </div>
        <button type="button" className="btn btn-primary" onClick={() => setModalDeck(null)}>
          <Plus size={16} />
          New Deck
        </button>
      </div>

      {loading && <LoadingState message="Loading your decks..." />}
      {!loading && error && <ErrorState message={error} onRetry={loadDecks} />}

      {!loading && !error && decksPage?.content?.length === 0 && (
        <EmptyState
          title="No decks yet"
          description="Create your first flashcard deck to start learning with spaced repetition."
          action={
            <button type="button" className="btn btn-primary" onClick={() => setModalDeck(null)}>
              <Plus size={16} />
              Create Your First Deck
            </button>
          }
        />
      )}

      {!loading && !error && decksPage?.content?.length > 0 && (
        <>
          <div className="grid-decks">
            {decksPage.content.map((deck) => (
              <article key={deck.id} className="panel" style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 10 }}>
                  <div>
                    <h2 style={{ margin: 0, fontSize: '1.15rem' }}>{deck.name}</h2>
                    {deck.description && (
                      <p style={{ margin: '4px 0 0', color: 'var(--text-muted)', fontSize: '0.88rem' }}>
                        {deck.description}
                      </p>
                    )}
                  </div>
                  <span className={`badge ${deck.dueTodayCards > 0 ? 'badge-due' : 'badge-clear'}`}>
                    {deck.dueTodayCards} due today
                  </span>
                </div>

                <div style={{ display: 'flex', gap: 12, fontSize: '0.86rem', color: 'var(--text-muted)' }}>
                  <span>
                    <BookOpen size={14} style={{ verticalAlign: 'text-bottom', marginRight: 4 }} />
                    {deck.totalCards} total {deck.totalCards === 1 ? 'card' : 'cards'}
                  </span>
                </div>

                <div style={{ display: 'flex', gap: 8, marginTop: 'auto', flexWrap: 'wrap' }}>
                  <Link
                    to={`/decks/${deck.id}/study`}
                    className={`btn btn-sm ${deck.dueTodayCards > 0 ? 'btn-primary' : 'btn-secondary'}`}
                  >
                    <Play size={14} />
                    {deck.dueTodayCards > 0 ? `Study (${deck.dueTodayCards})` : 'Study'}
                  </Link>
                  <Link to={`/decks/${deck.id}`} className="btn btn-secondary btn-sm">
                    <FolderOpen size={14} />
                    Cards
                  </Link>
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={() => setModalDeck(deck)}
                    aria-label={`Edit ${deck.name}`}
                  >
                    <Edit3 size={14} />
                  </button>
                  <button
                    type="button"
                    className="btn btn-danger btn-sm"
                    onClick={() => handleDelete(deck)}
                    aria-label={`Delete ${deck.name}`}
                  >
                    <Trash2 size={14} />
                  </button>
                </div>
              </article>
            ))}
          </div>

          {decksPage.totalPages > 1 && (
            <div className="pagination">
              <span>
                Page {decksPage.number + 1} of {decksPage.totalPages} ({decksPage.totalElements} decks)
              </span>
              <div style={{ display: 'flex', gap: 8 }}>
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  disabled={decksPage.first}
                  onClick={() => setPage((p) => p - 1)}
                >
                  Previous
                </button>
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  disabled={decksPage.last}
                  onClick={() => setPage((p) => p + 1)}
                >
                  Next
                </button>
              </div>
            </div>
          )}
        </>
      )}

      {modalDeck !== undefined && (
        <DeckModal deck={modalDeck} onClose={() => setModalDeck(undefined)} onSave={handleSave} />
      )}
    </div>
  );
}
