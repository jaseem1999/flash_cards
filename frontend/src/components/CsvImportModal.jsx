import { useState } from 'react';
import { Download, Upload, X } from 'lucide-react';
import { api } from '../api/client';

const SAMPLE_CSV = `front,back,tags
"What does HTTP 201 mean?","Created — the request succeeded and a new resource was created.","http,rest"
"What is BCrypt used for?","Adaptive cryptographic password hashing with built-in salt.","security"
"How many days is Leitner Box 3?","7 days between reviews.","leitner"
`;

export function CsvImportModal({ deckId, onClose, onImported }) {
  const [file, setFile] = useState(null);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState('');
  const [result, setResult] = useState(null);

  const downloadSample = () => {
    const blob = new Blob([SAMPLE_CSV], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = 'sample-flashcards.csv';
    link.click();
    URL.revokeObjectURL(url);
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    if (!file) {
      setError('Please choose a CSV file to import.');
      return;
    }

    setUploading(true);
    try {
      const importResult = await api.importCardsCsv(deckId, file);
      setResult(importResult);
      onImported();
    } catch (err) {
      setError(err.message || 'CSV import failed');
    } finally {
      setUploading(false);
    }
  };

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true">
      <div className="modal-card">
        <div className="modal-header">
          <h2 className="modal-title">Import Cards from CSV</h2>
          <button type="button" className="btn btn-secondary btn-sm" onClick={onClose} aria-label="Close">
            <X size={16} />
          </button>
        </div>

        <p style={{ marginTop: 0, color: 'var(--text-muted)', fontSize: '0.9rem' }}>
          Upload a UTF-8 CSV file with columns <code>front,back</code> (or optional third column{' '}
          <code>tags</code>). Imported cards start in Box 1 and are due today.
        </p>

        <div style={{ marginBottom: 16 }}>
          <button type="button" className="btn btn-secondary btn-sm" onClick={downloadSample}>
            <Download size={14} />
            Download Sample CSV
          </button>
        </div>

        {error && <div className="alert alert-error">{error}</div>}

        {result && (
          <div className="alert alert-success">
            <strong>Import complete:</strong> {result.importedCount} imported, {result.skippedCount} skipped.
            {result.errors?.length > 0 && (
              <ul style={{ margin: '8px 0 0', paddingLeft: 18 }}>
                {result.errors.slice(0, 5).map((item, idx) => (
                  <li key={idx}>
                    Line {item.lineNumber}: {item.message}
                  </li>
                ))}
              </ul>
            )}
          </div>
        )}

        <form onSubmit={handleSubmit}>
          <div className="form-group">
            <label className="form-label" htmlFor="csv-file">
              CSV File
            </label>
            <input
              id="csv-file"
              type="file"
              accept=".csv,text/csv"
              className="form-control"
              onChange={(e) => setFile(e.target.files?.[0] || null)}
            />
          </div>

          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 10 }}>
            <button type="button" className="btn btn-secondary" onClick={onClose}>
              {result ? 'Done' : 'Cancel'}
            </button>
            <button type="submit" className="btn btn-primary" disabled={uploading}>
              <Upload size={15} />
              {uploading ? 'Importing...' : 'Import CSV'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
