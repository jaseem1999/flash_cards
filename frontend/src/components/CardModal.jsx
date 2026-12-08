import { useState } from 'react';
import { X } from 'lucide-react';

export function CardModal({ card, onClose, onSave }) {
  const [frontText, setFrontText] = useState(card?.frontText || '');
  const [backText, setBackText] = useState(card?.backText || '');
  const [tags, setTags] = useState(card?.tags || '');
  const [errors, setErrors] = useState({});
  const [submitError, setSubmitError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const validate = () => {
    const next = {};
    if (!frontText.trim()) next.frontText = 'Front text is required';
    if (!backText.trim()) next.backText = 'Back text is required';
    if (tags.length > 255) next.tags = 'Tags must be at most 255 characters';
    setErrors(next);
    return Object.keys(next).length === 0;
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSubmitError('');
    if (!validate()) return;

    setSubmitting(true);
    try {
      await onSave({
        frontText: frontText.trim(),
        backText: backText.trim(),
        tags: tags.trim() || null,
      });
    } catch (err) {
      setSubmitError(err.message || 'Failed to save card');
      if (err.fieldErrors) setErrors(err.fieldErrors);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true">
      <div className="modal-card">
        <div className="modal-header">
          <h2 className="modal-title">{card ? 'Edit Card' : 'Add Flashcard'}</h2>
          <button type="button" className="btn btn-secondary btn-sm" onClick={onClose} aria-label="Close">
            <X size={16} />
          </button>
        </div>

        {submitError && <div className="alert alert-error">{submitError}</div>}

        <form onSubmit={handleSubmit} noValidate>
          <div className="form-group">
            <label className="form-label" htmlFor="card-front">
              Front (Question / Prompt) *
            </label>
            <textarea
              id="card-front"
              className="form-control"
              rows={3}
              value={frontText}
              onChange={(e) => setFrontText(e.target.value)}
              placeholder="Enter question or concept..."
              maxLength={2000}
            />
            {errors.frontText && <span className="field-error">{errors.frontText}</span>}
          </div>

          <div className="form-group">
            <label className="form-label" htmlFor="card-back">
              Back (Answer) *
            </label>
            <textarea
              id="card-back"
              className="form-control"
              rows={3}
              value={backText}
              onChange={(e) => setBackText(e.target.value)}
              placeholder="Enter answer or explanation..."
              maxLength={2000}
            />
            {errors.backText && <span className="field-error">{errors.backText}</span>}
          </div>

          <div className="form-group">
            <label className="form-label" htmlFor="card-tags">
              Tags (optional, comma-separated)
            </label>
            <input
              id="card-tags"
              className="form-control"
              value={tags}
              onChange={(e) => setTags(e.target.value)}
              placeholder="e.g., java, concurrency"
              maxLength={255}
            />
            {errors.tags && <span className="field-error">{errors.tags}</span>}
          </div>

          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 10 }}>
            <button type="button" className="btn btn-secondary" onClick={onClose}>
              Cancel
            </button>
            <button type="submit" className="btn btn-primary" disabled={submitting}>
              {submitting ? 'Saving...' : card ? 'Save Changes' : 'Add Card'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
