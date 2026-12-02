import { useEffect, useRef, useState } from 'react';

interface ManuscriptImageViewerProps {
    src: string;
    title: string;
    onClose: () => void;
}

/**
 * Interactive Manuscript & Map Image Viewer (Bishop `imagetools.js` + `BS.4`):
 * - Wheel / button / double-click zoom (0.5x–8x) & drag-to-pan
 * - 90° CW/CCW & fine angle rotation
 * - Live Brightness / Contrast / Invert / Grayscale filters + presets for faint ink/palimpsests
 * - Bishop-style adaptive canvas downscaling export (`shrink` loop 1.0 -> 0.2)
 */
export default function ManuscriptImageViewer({ src, title, onClose }: ManuscriptImageViewerProps) {
    const [zoom, setZoom] = useState(1);
    const [pan, setPan] = useState({ x: 0, y: 0 });
    const [rotation, setRotation] = useState(0);
    const [brightness, setBrightness] = useState(100);
    const [contrast, setContrast] = useState(100);
    const [invert, setInvert] = useState(false);
    const [grayscale, setGrayscale] = useState(false);
    const [sepia, setSepia] = useState(false);
    const [dragging, setDragging] = useState(false);
    const dragStart = useRef({ x: 0, y: 0, px: 0, py: 0 });
    const imgRef = useRef<HTMLImageElement>(null);

    useEffect(() => {
        const onKey = (e: KeyboardEvent) => {
            if (e.key === 'Escape') onClose();
            if (e.key === '+' || e.key === '=') setZoom(z => Math.min(8, +(z + 0.25).toFixed(2)));
            if (e.key === '-') setZoom(z => Math.max(0.5, +(z - 0.25).toFixed(2)));
            if (e.key === '0') resetAll();
        };
        window.addEventListener('keydown', onKey);
        return () => window.removeEventListener('keydown', onKey);
    }, [onClose]);

    const resetAll = () => {
        setZoom(1);
        setPan({ x: 0, y: 0 });
        setRotation(0);
        setBrightness(100);
        setContrast(100);
        setInvert(false);
        setGrayscale(false);
        setSepia(false);
    };

    const applyPreset = (preset: 'original' | 'contrast' | 'inverted' | 'sepia') => {
        if (preset === 'original') {
            setBrightness(100); setContrast(100); setInvert(false); setGrayscale(false); setSepia(false);
        } else if (preset === 'contrast') {
            setBrightness(110); setContrast(165); setInvert(false); setGrayscale(true); setSepia(false);
        } else if (preset === 'inverted') {
            setBrightness(105); setContrast(140); setInvert(true); setGrayscale(true); setSepia(false);
        } else {
            setBrightness(108); setContrast(130); setInvert(false); setGrayscale(false); setSepia(true);
        }
    };

    // Bishop `imagetools.js` adaptive canvas downscale export
    const downloadFilteredSnapshot = () => {
        const img = imgRef.current;
        if (!img) return;
        const canvas = document.createElement('canvas');
        const ctx = canvas.getContext('2d');
        if (!ctx) return;

        let shrink = 1.0;
        let dataUrl = '';
        while (shrink >= 0.2) {
            try {
                canvas.width = Math.max(1, Math.round(img.naturalWidth * shrink));
                canvas.height = Math.max(1, Math.round(img.naturalHeight * shrink));
                ctx.filter = filterCss;
                ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
                dataUrl = canvas.toDataURL('image/png');
                if (dataUrl && dataUrl !== 'data:,') break;
            } catch {
                break;
            }
            shrink *= 0.8;
        }
        if (dataUrl && dataUrl !== 'data:,') {
            const a = document.createElement('a');
            a.href = dataUrl;
            a.download = `${title.replace(/[^a-z0-9]+/gi, '_')}.png`;
            a.click();
        } else {
            window.open(src, '_blank', 'noopener,noreferrer');
        }
    };

    const filterCss = `brightness(${brightness}%) contrast(${contrast}%)${invert ? ' invert(100%)' : ''}${grayscale ? ' grayscale(100%)' : ''}${sepia ? ' sepia(65%)' : ''}`;

    return (
        <div className="fixed inset-0 z-[60] flex flex-col bg-black/95 text-white select-none">
            {/* Top Bar */}
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-gray-800 px-4 py-2.5 text-xs">
                <span className="font-semibold truncate max-w-md">{title}</span>
                <div className="flex flex-wrap items-center gap-1.5">
                    <button type="button" onClick={() => setZoom(z => Math.max(0.5, +(z - 0.25).toFixed(2)))} className="rounded bg-gray-800 px-2 py-1 hover:bg-gray-700">−</button>
                    <span className="tabular-nums w-12 text-center">{Math.round(zoom * 100)}%</span>
                    <button type="button" onClick={() => setZoom(z => Math.min(8, +(z + 0.25).toFixed(2)))} className="rounded bg-gray-800 px-2 py-1 hover:bg-gray-700">+</button>
                    <button type="button" onClick={() => setRotation(r => (r - 90 + 360) % 360)} className="rounded bg-gray-800 px-2 py-1 hover:bg-gray-700">↺ 90°</button>
                    <button type="button" onClick={() => setRotation(r => (r + 90) % 360)} className="rounded bg-gray-800 px-2 py-1 hover:bg-gray-700">↻ 90°</button>
                    <button type="button" onClick={resetAll} className="rounded bg-gray-800 px-2 py-1 hover:bg-gray-700">Reset</button>
                    <button type="button" onClick={downloadFilteredSnapshot} className="rounded bg-indigo-600 px-2.5 py-1 font-medium hover:bg-indigo-500">Save PNG</button>
                    <button type="button" onClick={onClose} className="rounded bg-gray-800 px-2.5 py-1 hover:bg-red-700">✕</button>
                </div>
            </div>

            {/* Interactive Canvas Viewport */}
            <div
                className="flex-1 overflow-hidden flex items-center justify-center cursor-grab active:cursor-grabbing"
                onWheel={e => {
                    e.preventDefault();
                    setZoom(z => Math.max(0.5, Math.min(8, +(z + (e.deltaY < 0 ? 0.2 : -0.2)).toFixed(2))));
                }}
                onMouseDown={e => {
                    setDragging(true);
                    dragStart.current = { x: e.clientX, y: e.clientY, px: pan.x, py: pan.y };
                }}
                onMouseMove={e => {
                    if (!dragging) return;
                    setPan({
                        x: dragStart.current.px + (e.clientX - dragStart.current.x),
                        y: dragStart.current.py + (e.clientY - dragStart.current.y),
                    });
                }}
                onMouseUp={() => setDragging(false)}
                onMouseLeave={() => setDragging(false)}
                onDoubleClick={() => setZoom(z => (z > 1.5 ? 1 : 2.5))}
            >
                <img
                    ref={imgRef}
                    src={src}
                    alt={title}
                    crossOrigin="anonymous"
                    draggable={false}
                    style={{
                        transform: `translate(${pan.x}px, ${pan.y}px) scale(${zoom}) rotate(${rotation}deg)`,
                        filter: filterCss,
                        transition: dragging ? 'none' : 'transform 120ms ease-out',
                    }}
                    className="max-h-[80vh] max-w-[90vw] object-contain"
                />
            </div>

            {/* Bottom Manuscript Inspection Filters Toolbar */}
            <div className="flex flex-wrap items-center justify-center gap-4 border-t border-gray-800 bg-gray-950/90 px-4 py-2.5 text-xs">
                <div className="flex gap-1.5">
                    <button type="button" onClick={() => applyPreset('original')} className="rounded border border-gray-700 px-2 py-1 hover:bg-gray-800">Original</button>
                    <button type="button" onClick={() => applyPreset('contrast')} className="rounded border border-gray-700 px-2 py-1 hover:bg-gray-800">High Contrast</button>
                    <button type="button" onClick={() => applyPreset('inverted')} className="rounded border border-gray-700 px-2 py-1 hover:bg-gray-800">Inverted</button>
                    <button type="button" onClick={() => applyPreset('sepia')} className="rounded border border-gray-700 px-2 py-1 hover:bg-gray-800">Sepia</button>
                </div>
                <label className="flex items-center gap-1.5">
                    Brightness
                    <input type="range" min={40} max={200} value={brightness} onChange={e => setBrightness(Number(e.target.value))} className="w-24" />
                </label>
                <label className="flex items-center gap-1.5">
                    Contrast
                    <input type="range" min={50} max={250} value={contrast} onChange={e => setContrast(Number(e.target.value))} className="w-24" />
                </label>
                <label className="flex items-center gap-1 cursor-pointer">
                    <input type="checkbox" checked={invert} onChange={e => setInvert(e.target.checked)} />
                    Invert
                </label>
                <label className="flex items-center gap-1 cursor-pointer">
                    <input type="checkbox" checked={grayscale} onChange={e => setGrayscale(e.target.checked)} />
                    Grayscale
                </label>
            </div>
        </div>
    );
}
