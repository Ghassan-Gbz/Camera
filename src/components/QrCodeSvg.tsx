import { useEffect, useState } from 'react';
import QRCode from 'qrcode';

interface QrCodeSvgProps {
  value: string;
  size?: number;
}

export function QrCodeSvg({ value, size = 188 }: QrCodeSvgProps) {
  const [svgMarkup, setSvgMarkup] = useState<string>('');
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    QRCode.toString(value, {
      type: 'svg',
      width: size,
      margin: 2,
      color: { dark: '#09090d', light: '#ffffff' },
    })
      .then((svg) => {
        if (active) {
          setSvgMarkup(svg);
          setError(null);
        }
      })
      .catch(() => {
        if (active) setError('Unable to encode QR code');
      });
    return () => {
      active = false;
    };
  }, [value, size]);

  if (error) {
    return (
      <div
        className="flex items-center justify-center rounded-xl border border-slate-300 dark:border-white/15 bg-white text-slate-600 text-xs p-4 text-center"
        style={{ width: size, height: size }}
      >
        {error}
      </div>
    );
  }

  return (
    <div
      className="rounded-xl bg-white p-2 inline-flex items-center justify-center border border-slate-200 dark:border-white/10"
      aria-label="QR pairing code"
      dangerouslySetInnerHTML={{ __html: svgMarkup }}
    />
  );
}
