import React, { Suspense, lazy, useEffect, useState } from 'react';
import { Outlet } from '@tanstack/react-router';
import Navbar from './components/NavBar';

const Background3D = lazy(() => import('./components/Background3D'));

const CSS_BACKGROUND_STYLE = {
  position: 'fixed',
  top: 0,
  left: 0,
  width: '100vw',
  height: '100vh',
  zIndex: -1,
  pointerEvents: 'none',
  background:
    'radial-gradient(circle at 20% 20%, rgba(0, 240, 255, 0.08), transparent 45%), ' +
    'radial-gradient(circle at 80% 80%, rgba(157, 78, 221, 0.08), transparent 45%), ' +
    '#0a0b10',
};

const BackgroundFallback = () => <div aria-hidden="true" style={CSS_BACKGROUND_STYLE} />;

const usePrefersReducedMotion = () => {
  const [reduced, setReduced] = useState(() => {
    if (typeof window === 'undefined' || !window.matchMedia) {
      return false;
    }
    return window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  });

  useEffect(() => {
    if (typeof window === 'undefined' || !window.matchMedia) {
      return undefined;
    }
    const mediaQuery = window.matchMedia('(prefers-reduced-motion: reduce)');
    const onChange = (event) => setReduced(event.matches);
    mediaQuery.addEventListener('change', onChange);
    return () => mediaQuery.removeEventListener('change', onChange);
  }, []);

  return reduced;
};

const RootLayout = () => {
  const prefersReducedMotion = usePrefersReducedMotion();

  return (
    <>
      {prefersReducedMotion ? (
        <BackgroundFallback />
      ) : (
        <Suspense fallback={<BackgroundFallback />}>
          <Background3D />
        </Suspense>
      )}
      <div
        className="app-container"
        style={{ position: 'relative', zIndex: 1, minHeight: '100vh', display: 'flex', flexDirection: 'column' }}
      >
        <Navbar />
        <main style={{ flex: 1 }}>
          <Suspense fallback={<div style={{ minHeight: '60vh' }} />}>
            <Outlet />
          </Suspense>
        </main>
      </div>
    </>
  );
};

export default RootLayout;
