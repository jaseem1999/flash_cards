import { useCallback, useEffect, useState } from 'react';
import { ArrowLeft, Edit3, Play, Plus, Search, Trash2, Upload } from 'lucide-react';
import { Link, useParams } from 'react-router-dom';
import { api } from '../api/client';
import { CardModal } from '../components/CardModal';
import { CsvImportModal } from '../components/CsvImportModal';
import { EmptyState, ErrorState, LoadingState } from '../components/StateFeedback';

export function DeckDetailPage() {
  const { deckId } = useParams();
  const [deck, setDeck] = useState(null);
  const [cardsPage, setCardsPage] = useState(null);
  const [page, setPage] = useState(0);
  const [searchInput, setSearchInput] = useState('');
  const [searchQuery, setSearchQuery] = useState('');
  const [boxFilter, setBoxFilter] = useState('');
  const [dueOnly, setDueOnly] = useState(false);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [modalCard, setModalCard] = useState(undefined);
  const [showImport, setShowImport] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [deckData, cardsData] = await Promise.all([
        api.getDeck(deckId),
        api.listCards(deckId, {
          page,
          size: 15,
          search: searchQuery,
          boxNumber: boxFilter,
          dueOnly,
        }),
      ]);
      setDeck(deckData);
      setCardsPage(cardsData);
    } catch (err) {
      setError(err.message || 'Failed to load deck details');
    } finally {
      setLoading(false);
    }
  }, [deckId, page, searchQuery, boxFilter, dueOnly]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleSearchSubmit = (e) => {
    e.preventDefault();
    setPage(0);
    setSearchQuery(searchInput);
  };

  const handleSaveCard = async (payload) => {
    if (modalCard) {
      await api.updateCard(deckId, modalCard.id, payload);
    } else {
      await api.createCard(deckId, payload);
    }
    setModalCard(undefined);
    await loadData();
  };

  const handleDeleteCard = async (card) => {
    if (!window.confirm('Delete this card?')) return;
    try {
      await api.deleteCard(deckId, card.id);
      await loadData();
    } catch (err) {
      setError(err.message || 'Failed to delete card');
    }
  };

  if (loading && !deck) {
    return (
      <div className="container">
        <LoadingState message="Loading deck and cards..." />
      </div>
    );
  }

  if (error && !deck) {
    return (
      <div className="container">
        <ErrorState message={error} onRetry={loadData} />
      </div>
    );
  }

  return (
    <div className="container">
      <div style={{ marginBottom: 14 }}>
        <Link to="/decks" className="btn btn-secondary btn-sm">
          <ArrowLeft size={14} />
          Back to Decks
        </Link>
      </div>

      <div className="page-header">
        <div>
          <h1 className="page-title">{deck?.name}</h1>
          {deck?.description && <p className="page-subtitle">{deck.description}</p>}
          <div style={{ display: 'flex', gap: 10, marginTop: 10 }}>
            <span className="badge badge-box">{deck?.totalCards ?? 0} total cards</span>
            <span className={`badge ${(deck?.dueTodayCards ?? 0) > 0 ? 'badge-due' : 'badge-clear'}`}>
              {deck?.dueTodayCards ?? 0} due today
            </span>
          </div>
        </div>

        <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
          <Link to={`/decks/${deckId}/study`} className="btn btn-primary">
            <Play size={16} />
            Study Due ({deck?.dueTodayCards ?? 0})
          </Link>
          <button type="button" className="btn btn-secondary" onClick={() => setShowImport(true)}>
            <Upload size={16} />
            Import CSV
          </button>
          <button type="button" className="btn btn-secondary" onClick={() => setModalCard(null)}>
            <Plus size={16} />
            Add Card
          </button>
        </div>
      </div>

      <div className="panel" style={{ marginBottom: 18 }}>
        <form className="toolbar" onSubmit={handleSearchSubmit} style={{ marginBottom: 0 }}>
          <div style={{ position: 'relative', flex: '1 1 240px' }}>
            <input
              className="form-control"
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
              placeholder="Search front, back, or tags..."
              aria-label="Search cards"
            />
          </div>
          <select
            className="form-control"
            style={{ width: 'auto', minWidth: 130 }}
            value={boxFilter}
            onChange={(e) => {
              setPage(0);
              setBoxFilter(e.target.value);
            }}
            aria-label="Filter by Leitner box"
          >
            <option value="">All Boxes</option>
            <option value="1">Box 1 (1d)</option>
            <option value="2">Box 2 (3d)</option>
            <option value="3">Box 3 (7d)</option>
            <option value="4">Box 4 (14d)</option>
          </select>
          <label style={{ display: 'inline-flex', alignItems: 'center', gap: 6, fontSize: '0.9rem' }}>
            <input
              type="checkbox"
              checked={dueOnly}
              onChange={(e) => {
                setPage(0);
                setDueOnly(e.target.checked);
              }}
            />
            Due today only
          </label>
          <button type="submit" className="btn btn-secondary btn-sm">
            <Search size={14} />
            Search
          </button>
          {(searchQuery || boxFilter || dueOnly) && (
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={() => {
                setSearchInput('');
                setSearchQuery('');
                setBoxFilter('');
                setDueOnly(false);
                setPage(0);
              }}
            >
              Clear
            </button>
          )}
        </form>
      </div>

      {error && <div className="alert alert-error">{error}</div>}
      {loading && <LoadingState message="Refreshing cards..." />}

      {!loading && cardsPage?.content?.length === 0 && (
        <EmptyState
          title="No matching cards"
          description={
            searchQuery || boxFilter || dueOnly
              ? 'Try clearing your search or filters.'
              : 'Add your first flashcard or import a CSV file to populate this deck.'
          }
          action={
            <button type="button" className="btn btn-primary" onClick={() => setModalCard(null)}>
              <Plus size={16} />
              Add Flashcard
            </button>
          }
        />
      )}

      {!loading && cardsPage?.content?.length > 0 && (
        <div className="panel">
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Front</th>
                  <th>Back</th>
                  <th>Box</th>
                  <th>Next Review</th>
                  <th>Reviews</th>
                  <th style={{ textAlign: 'right' }}>Actions</th>
                </tr>
              </thead>
              <tbody>
                {cardsPage.content.map((card) => (
                  <tr key={card.id}>
                    <td style={{ maxWidth: 260 }}>
                      <div style={{ fontWeight: 600 }}>{card.frontText}</div>
                      {card.tags && (
                        <div style={{ marginTop: 4, display: 'flex', gap: 4, flexWrap: 'wrap' }}>
                          {card.tags.split(',').map((t, idx) => (
                            <span key={idx} className="badge badge-tag">
                              {t.trim()}
                            </span>
                          ))}
                        </div>
                      )}
                    </td>
                    <td style={{ maxWidth: 280, color: 'var(--text-muted)' }}>{card.backText}</td>
                    <td>
                      <span className="badge badge-box">Box {card.boxNumber}</span>
                    </td>
                    <td>
                      <span className={`badge ${card.dueToday ? 'badge-due' : 'badge-clear'}`}>
                        {card.dueToday ? `Due (${card.nextReviewDate})` : card.nextReviewDate}
                      </span>
                    </td>
                    <td>
                      {card.reviewCount} ({card.lapseCount} lapses)
                    </td>
                    <td style={{ textAlign: 'right', whiteSpace: 'nowrap' }}>
                      <button
                        type="button"
                        className="btn btn-secondary btn-sm"
                        style={{ marginRight: 6 }}
                        onClick={() => setModalCard(card)}
                        aria-label="Edit card"
                      >
                        <Edit3 size={14} />
                      </button>
                      <button
                        type="button"
                        className="btn btn-danger btn-sm"
                        onClick={() => handleDeleteCard(card)}
                        aria-label="Delete card"
                      >
                        <Trash2 size={14} />
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          {cardsPage.totalPages > 1 && (
            <div className="pagination">
              <span>
                Page {cardsPage.number + 1} of {cardsPage.totalPages} ({cardsPage.totalElements} cards)
              </span>
              <div style={{ display: 'flex', gap: 8 }}>
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  disabled={cardsPage.first}
                  onClick={() => setPage((p) => p - 1)}
                >
                  Previous
                </button>
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  disabled={cardsPage.last}
                  onClick={() => setPage((p) => p + 1)}
                >
                  Next
                </button>
              </div>
            </div>
          )}
        </div>
      )}

      {modalCard !== undefined && (
        <CardModal card={modalCard} onClose={() => setModalCard(undefined)} onSave={handleSaveCard} />
      )}

      {showImport && (
        <CsvImportModal
          deckId={deckId}
          onClose={() => setShowImport(false)}
          onImported={loadData}
        />
      )}
    </div>
  );
}
