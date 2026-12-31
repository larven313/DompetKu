import React, { useCallback, useRef, useState } from 'react';
import { RefreshIcon } from './Icons';

const PULL_THRESHOLD = 68;
const MAX_PULL = 104;

export const PullToRefresh: React.FC<{
  onRefresh: () => void | Promise<void>;
  children: React.ReactNode;
  className?: string;
}> = ({ onRefresh, children, className = '' }) => {
  const startYRef = useRef<number | null>(null);
  const pullingRef = useRef(false);
  const [pullDistance, setPullDistance] = useState(0);
  const [refreshing, setRefreshing] = useState(false);

  const isAtTop = () => window.scrollY <= 2;

  const finishPull = useCallback(async () => {
    if (!pullingRef.current) return;
    pullingRef.current = false;
    startYRef.current = null;
    if (pullDistance >= PULL_THRESHOLD && !refreshing) {
      setRefreshing(true);
      setPullDistance(52);
      try {
        await onRefresh();
        await new Promise((r) => setTimeout(r, 420));
      } finally {
        setRefreshing(false);
        setPullDistance(0);
      }
    } else {
      setPullDistance(0);
    }
  }, [onRefresh, pullDistance, refreshing]);

  const handleStart = (clientY: number) => {
    if (refreshing || !isAtTop()) return;
    startYRef.current = clientY;
    pullingRef.current = false;
  };

  const handleMove = (clientY: number) => {
    if (refreshing || startYRef.current === null) return;
    const delta = clientY - startYRef.current;
    if (delta > 6 && isAtTop()) {
      pullingRef.current = true;
      const damped = Math.min(MAX_PULL, Math.round(delta * 0.55));
      setPullDistance(damped);
    } else if (delta <= 0 && pullingRef.current) {
      setPullDistance(0);
      pullingRef.current = false;
    }
  };

  const readyToRelease = pullDistance >= PULL_THRESHOLD;

  return (
    <div
      className={`relative ${className}`}
      onTouchStart={(e) => handleStart(e.touches[0]?.clientY ?? 0)}
      onTouchMove={(e) => handleMove(e.touches[0]?.clientY ?? 0)}
      onTouchEnd={finishPull}
      onTouchCancel={finishPull}
      onMouseDown={(e) => {
        if (e.button === 0 && (e.target as HTMLElement)?.closest('input,textarea,select,button') === null) {
          handleStart(e.clientY);
        }
      }}
      onMouseMove={(e) => {
        if (startYRef.current !== null && e.buttons === 1) {
          handleMove(e.clientY);
        }
      }}
      onMouseUp={finishPull}
      onMouseLeave={finishPull}
    >
      <div
        style={{
          height: pullDistance > 0 ? `${pullDistance}px` : '0px',
          opacity: pullDistance > 6 ? Math.min(1, pullDistance / 44) : 0,
        }}
        className="overflow-hidden transition-[height,opacity] duration-150 flex items-center justify-center"
        aria-live="polite"
      >
        <div className="flex items-center gap-2 rounded-lg bg-emerald-50 border border-emerald-200 px-3 py-1.5 text-xs font-semibold text-emerald-800">
          <span className={refreshing ? 'animate-spin inline-flex w-4 h-4 items-center justify-center' : readyToRelease ? 'rotate-180 inline-flex transition-transform w-4 h-4 items-center justify-center' : 'inline-flex transition-transform w-4 h-4 items-center justify-center'}>
            <RefreshIcon />
          </span>
          <span>
            {refreshing
              ? 'Menyegarkan data...'
              : readyToRelease
              ? 'Lepas untuk menyegarkan'
              : 'Tarik ke bawah untuk menyegarkan'}
          </span>
        </div>
      </div>
      {children}
    </div>
  );
};
