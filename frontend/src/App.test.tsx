import { describe, it, expect, beforeEach, vi } from 'vitest';
import { screen, fireEvent } from '@testing-library/react';
import { ThemeProvider } from './context/ThemeContext';
import { renderWithProviders, testUser } from './test/utils';
import App from './App';

// Pages fetch data on mount; there is no server in unit tests.
globalThis.fetch = vi.fn(() => new Promise<Response>(() => {}));

function renderApp(initialRoute = '/', signedIn = true) {
  return renderWithProviders(
    <ThemeProvider>
      <App />
    </ThemeProvider>,
    { route: initialRoute, user: signedIn ? testUser : null }
  );
}

describe('App', () => {
  beforeEach(() => {
    window.localStorage.clear();
    document.documentElement.removeAttribute('data-theme');
  });

  it('renders the app title', () => {
    renderApp();
    expect(screen.getByText('Guitar Tutorial Manager')).toBeInTheDocument();
  });

  it('renders navigation links', () => {
    renderApp();
    expect(screen.getByText('Library')).toBeInTheDocument();
    expect(screen.getByText('Playlists')).toBeInTheDocument();
  });

  it('renders theme toggle button', () => {
    renderApp();
    const toggle = screen.getByRole('button', { name: /switch to .* mode/i });
    expect(toggle).toBeInTheDocument();
  });

  it('toggles theme without page reload', () => {
    renderApp();
    const toggle = screen.getByRole('button', { name: /switch to dark mode/i });

    fireEvent.click(toggle);
    expect(document.documentElement.getAttribute('data-theme')).toBe('dark');

    // After toggling, the button label should change
    const toggleAfter = screen.getByRole('button', { name: /switch to light mode/i });
    expect(toggleAfter).toBeInTheDocument();
  });

  it('renders SongLibrary placeholder at /', () => {
    renderApp('/');
    expect(screen.getByText('Song Library')).toBeInTheDocument();
  });

  it('renders TutorialDetail at /tutorials/:id', async () => {
    renderApp('/tutorials/test-song');
    // Lazy-loaded page; "Library" appears in both nav link and breadcrumb
    expect(await screen.findByText('Loading…', {}, { timeout: 5000 })).toBeInTheDocument();
    expect(screen.getAllByText('Library').length).toBeGreaterThanOrEqual(2);
  });

  it('renders PlaylistManager placeholder at /playlists', () => {
    renderApp('/playlists');
    expect(screen.getByRole('heading', { name: 'Playlists', level: 2 })).toBeInTheDocument();
  });

  it('Library nav link is active on home route', () => {
    renderApp('/');
    const libraryLink = screen.getByText('Library');
    expect(libraryLink).toHaveClass('active');
  });

  it('Playlists nav link is active on playlists route', () => {
    renderApp('/playlists');
    const playlistsLink = screen.getByRole('link', { name: 'Playlists' });
    expect(playlistsLink).toHaveClass('active');
  });

  it('hides personal navigation and redirects protected pages when signed out', () => {
    renderApp('/playlists', false);
    expect(screen.queryByText('Playlists')).not.toBeInTheDocument();
    expect(screen.getAllByText('Sign In').length).toBeGreaterThan(0);
    expect(screen.getByText('Welcome Back')).toBeInTheDocument();
  });
});
