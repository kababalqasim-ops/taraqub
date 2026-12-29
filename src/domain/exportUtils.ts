import type { RoundHistory } from '../types/taraqqub';
import { formatDeltaSeconds, takeCodePoints } from './arabicNormalizer';

export function exportRoundCsv(round: RoundHistory): void {
  const header = 'rank,username,elapsed_ms\n';
  const rows = round.topWinners.map((winner) => {
    const needsPrefix = ['=', '+', '-', '@'].includes(winner.username.charAt(0));
    const safe = (needsPrefix ? `'${winner.username}` : winner.username).replaceAll('"', '""');
    return `${winner.rank},"${safe}",${winner.deltaMs}`;
  });
  const blob = new Blob([`\uFEFF${header}${rows.join('\n')}`], { type: 'text/csv;charset=utf-8' });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = 'taraqub-results.csv';
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
}

export function exportRoundImage(round: RoundHistory): boolean {
  try {
    const winners = round.topWinners;
    const width = 1080;
    const height = Math.max(720, 260 + winners.length * 108);
    const canvas = document.createElement('canvas');
    canvas.width = width;
    canvas.height = height;
    const ctx = canvas.getContext('2d');
    if (!ctx) return false;

    ctx.fillStyle = '#101C28';
    ctx.fillRect(0, 0, width, height);

    ctx.fillStyle = '#EFB38B';
    ctx.font = '700 62px "YearOfTheCamel", "ReadexPro", sans-serif';
    ctx.textAlign = 'right';
    ctx.fillText('ترقّب', 1000, 100);

    ctx.fillStyle = '#C2D0D7';
    ctx.font = '500 30px "ReadexPro", sans-serif';
    ctx.fillText(round.promptLabel || 'نتائج الجولة', 1000, 148);

    ctx.strokeStyle = 'rgba(244, 188, 145, 0.35)';
    ctx.lineWidth = 2;
    ctx.beginPath();
    ctx.moveTo(80, 174);
    ctx.lineTo(1000, 174);
    ctx.stroke();

    winners.forEach((w, i) => {
      const y = 248 + i * 108;
      ctx.fillStyle = i === 0 ? '#F4BC91' : '#F7F3E7';
      ctx.font = `${i === 0 ? 700 : 500} 36px "ReadexPro", sans-serif`;
      ctx.textAlign = 'right';
      const safeName = takeCodePoints(w.username, 32);
      ctx.fillText(`${w.rank}  ${safeName}`, 1000, y);

      ctx.textAlign = 'left';
      ctx.fillStyle = i === 0 ? '#F4BC91' : '#C2D0D7';
      ctx.fillText(formatDeltaSeconds(w.deltaMs), 80, y);

      if (i < winners.length - 1) {
        ctx.strokeStyle = 'rgba(194, 208, 215, 0.14)';
        ctx.lineWidth = 1;
        ctx.beginPath();
        ctx.moveTo(80, y + 32);
        ctx.lineTo(1000, y + 32);
        ctx.stroke();
      }
    });

    const url = canvas.toDataURL('image/png');
    const link = document.createElement('a');
    link.href = url;
    link.download = 'taraqub-results.png';
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    return true;
  } catch {
    return false;
  }
}
