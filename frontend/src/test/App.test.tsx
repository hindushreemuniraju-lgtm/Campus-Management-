import { render, screen, fireEvent } from '@testing-library/react';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { App } from '../App';

describe('SmartCampus Phase 1 Frontend', () => {
  beforeEach(() => {
    localStorage.clear();
    document.documentElement.classList.remove('dark');
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((input: RequestInfo | URL) => {
        const url = String(input);
        if (url.includes('/auth/me')) {
          return Promise.resolve({
            ok: false,
            status: 401,
            json: async () => ({ success: false, message: 'Authentication required' }),
          });
        }
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => ({
            success: true,
            data: {
              status: 'UP',
              application: 'SmartCampus',
              phase: 'phase-1-foundation',
              database: 'CONNECTED',
              timestamp: '2026-12-22T05:00:00Z',
            },
            timestamp: '2026-12-22T05:00:00Z',
          }),
        });
      }),
    );
  });

  it('renders the hero heading and three portal cards', async () => {
    render(<App />);
    expect(screen.getByRole('heading', { name: /Your Campus\./i })).toBeInTheDocument();
    expect(screen.getByText('Student Portal')).toBeInTheDocument();
    expect(screen.getByText('Teacher Portal')).toBeInTheDocument();
    expect(screen.getByText('Admin Portal')).toBeInTheDocument();
    expect(await screen.findByText(/API: UP/i)).toBeInTheDocument();
  });

  it('defaults to light mode + deep-teal palette and persists theme & palette selections', async () => {
    render(<App />);
    await screen.findByText(/API: UP/i);
    expect(document.documentElement.classList.contains('dark')).toBe(false);
    expect(document.documentElement.getAttribute('data-palette')).toBe('deep-teal');

    fireEvent.click(screen.getAllByRole('button', { name: /Dark theme/i })[0]);
    expect(document.documentElement.classList.contains('dark')).toBe(true);
    expect(localStorage.getItem('smartcampus-theme')).toBe('dark');

    fireEvent.click(screen.getAllByRole('button', { name: /System theme/i })[0]);
    expect(localStorage.getItem('smartcampus-theme')).toBe('system');

    // Open Appearance Settings panel and verify all 7 palettes
    fireEvent.click(screen.getAllByRole('button', { name: /Open appearance settings/i })[0]);
    expect(screen.getByText('Arctic Glass')).toBeInTheDocument();
    expect(screen.getByText('Sunset Glass')).toBeInTheDocument();
    expect(screen.getByText('Obsidian & Champagne')).toBeInTheDocument();
    expect(screen.getByText('Forest & Bloom')).toBeInTheDocument();
    expect(screen.getByText('Ink & Coral')).toBeInTheDocument();
    expect(screen.getByText('Jet & Cherry')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Obsidian & Champagne/i }));
    expect(document.documentElement.getAttribute('data-palette')).toBe('obsidian-champagne');
    expect(localStorage.getItem('smartcampus-palette')).toBe('obsidian-champagne');
  });

  it('renders auth placeholder and clearly labelled fictional dashboard previews', async () => {
    window.history.pushState({}, '', '/login');
    render(<App />);
    expect(screen.getByRole('heading', { name: /Sign in to SmartCampus/i })).toBeInTheDocument();

    window.history.pushState({}, '', '/activate');
    render(<App />);
    expect(screen.getByRole('heading', { name: /Activate Your Account/i })).toBeInTheDocument();

    window.history.pushState({}, '', '/preview/student');
    render(<App />);
    expect(screen.getAllByText(/PHASE 1 UI PREVIEW — Fictional sample data only/i).length).toBeGreaterThan(0);
    expect(screen.getByText(/Rahul Kumar \(Fictional\)/i)).toBeInTheDocument();

    window.history.pushState({}, '', '/preview/teacher');
    render(<App />);
    expect(screen.getByText(/Prof\. Kumar \(Fictional\)/i)).toBeInTheDocument();

    window.history.pushState({}, '', '/preview/admin');
    render(<App />);
    expect(screen.getByText(/Campus Administrator \(Fictional\)/i)).toBeInTheDocument();
  });

  it('redirects unauthenticated users from protected routes to login', async () => {
    window.history.pushState({}, '', '/admin/import');
    render(<App />);
    expect(await screen.findByRole('heading', { name: /Sign in to SmartCampus/i })).toBeInTheDocument();
  });
});
