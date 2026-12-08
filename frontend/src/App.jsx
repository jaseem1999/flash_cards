import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { Navbar } from './components/Navbar';
import { LoadingState } from './components/StateFeedback';
import { AuthProvider, useAuth } from './context/AuthContext';
import { AdminPage } from './pages/AdminPage';
import { AuthPage } from './pages/AuthPage';
import { DeckDetailPage } from './pages/DeckDetailPage';
import { DecksPage } from './pages/DecksPage';
import { StatsPage } from './pages/StatsPage';
import { StudyPage } from './pages/StudyPage';

function ProtectedLayout({ children, requiredRole }) {
  const { user, loading } = useAuth();

  if (loading) {
    return (
      <div className="container">
        <LoadingState message="Restoring your session..." />
      </div>
    );
  }

  if (!user) {
    return <Navigate to="/login" replace />;
  }

  if (requiredRole && user.role !== requiredRole) {
    return <Navigate to="/decks" replace />;
  }

  return (
    <>
      <Navbar />
      <main>{children}</main>
    </>
  );
}

function PublicOnlyRoute({ children }) {
  const { user, loading } = useAuth();
  if (loading) {
    return (
      <div className="container">
        <LoadingState message="Checking session..." />
      </div>
    );
  }
  return user ? <Navigate to="/decks" replace /> : children;
}

export function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route
            path="/login"
            element={
              <PublicOnlyRoute>
                <AuthPage />
              </PublicOnlyRoute>
            }
          />
          <Route
            path="/decks"
            element={
              <ProtectedLayout>
                <DecksPage />
              </ProtectedLayout>
            }
          />
          <Route
            path="/decks/:deckId"
            element={
              <ProtectedLayout>
                <DeckDetailPage />
              </ProtectedLayout>
            }
          />
          <Route
            path="/decks/:deckId/study"
            element={
              <ProtectedLayout>
                <StudyPage />
              </ProtectedLayout>
            }
          />
          <Route
            path="/stats"
            element={
              <ProtectedLayout>
                <StatsPage />
              </ProtectedLayout>
            }
          />
          <Route
            path="/admin"
            element={
              <ProtectedLayout requiredRole="ADMIN">
                <AdminPage />
              </ProtectedLayout>
            }
          />
          <Route path="*" element={<Navigate to="/decks" replace />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}

export default App;
