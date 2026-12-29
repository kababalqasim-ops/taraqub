import { EMPTY_INBOX_STATS, type LiveComment, type RoundInboxStats, type RoundMode } from '../types/taraqqub';

export interface IngressSource {
  connectionId: number;
  mode: RoundMode;
}

export interface IngressFrame {
  comments: LiveComment[];
  observed: number;
  invalid?: number;
  dropped?: number;
  unknownLoss?: boolean;
}

export interface IngressTicket {
  generation: number;
  source: IngressSource;
  receivedNano: number;
  serial: number;
}

function sameSource(a: IngressSource | null, b: IngressSource | null): boolean {
  if (!a || !b) return false;
  return a.connectionId === b.connectionId && a.mode === b.mode;
}

export class RoundEventInbox {
  private readonly capacity: number;
  private queue: LiveComment[] = [];
  private generation = -1;
  private source: IngressSource | null = null;
  private openedAt = Number.MAX_SAFE_INTEGER;
  private accepting = false;
  private closing = false;
  private serial = 0;
  private pending: IngressTicket | null = null;
  private lastSequence: number | null = null;
  private lastArrival: number | null = null;
  private counters: RoundInboxStats = { ...EMPTY_INBOX_STATS };
  public invalidReason: string | null = null;

  constructor(capacity = 4096) {
    this.capacity = Math.max(1, capacity);
  }

  reset(gen: number, stream: IngressSource | null, startNano: number, open: boolean): void {
    this.generation = gen;
    this.source = stream;
    this.openedAt = startNano;
    this.accepting = open && stream !== null;
    this.closing = false;
    this.pending = null;
    this.queue = [];
    this.counters = { ...EMPTY_INBOX_STATS };
    this.invalidReason = null;
    this.lastSequence = null;
    this.lastArrival = null;
  }

  begin(stream: IngressSource, receivedNano: number): IngressTicket | null {
    if (!sameSource(stream, this.source) || !this.accepting || this.closing || this.invalidReason !== null) {
      this.counters.rejected++;
      return null;
    }
    if (receivedNano < this.openedAt) {
      this.counters.late++;
      return null;
    }
    if (this.pending !== null) {
      this.invalidate('Concurrent frames: source order is uncertain', true);
      return null;
    }
    const ticket: IngressTicket = {
      generation: this.generation,
      source: stream,
      receivedNano,
      serial: ++this.serial,
    };
    this.pending = ticket;
    return ticket;
  }

  complete(ticket: IngressTicket, frame: IngressFrame): void {
    if (this.pending !== ticket || ticket.generation !== this.generation || !sameSource(ticket.source, this.source)) {
      return;
    }
    this.pending = null;
    this.counters.received += frame.observed;
    this.counters.invalid += frame.invalid ?? 0;
    this.counters.dropped += frame.dropped ?? 0;
    this.counters.unknownLoss = this.counters.unknownLoss || Boolean(frame.unknownLoss);

    if (frame.unknownLoss || (frame.dropped ?? 0) > 0) {
      this.invalidate('Incomplete or oversized relay frame', Boolean(frame.unknownLoss));
    }
    if (this.invalidReason !== null) {
      this.counters.dropped += frame.comments.length;
      return;
    }
    if (frame.comments.length > this.capacity - this.queue.length) {
      this.counters.dropped += frame.comments.length;
      this.counters.overload = true;
      this.invalidate('Comment capacity exceeded', false);
      return;
    }
    for (const comment of frame.comments) {
      if (
        comment.arrivedNano !== ticket.receivedNano ||
        (this.lastSequence !== null && comment.sequenceNumber <= this.lastSequence) ||
        (this.lastArrival !== null && comment.arrivedNano < this.lastArrival)
      ) {
        this.invalidate('Non-monotonic local event sequence', true);
        this.counters.dropped += frame.comments.length;
        return;
      }
      this.lastSequence = comment.sequenceNumber;
      this.lastArrival = comment.arrivedNano;
    }
    for (const comment of frame.comments) {
      this.queue.push(comment);
    }
    this.counters.accepted += frame.comments.length;
    if (this.queue.length > this.counters.peakBacklog) {
      this.counters.peakBacklog = this.queue.length;
    }
  }

  poll(): LiveComment | null {
    if (this.invalidReason !== null) return null;
    return this.queue.shift() ?? null;
  }

  processed(): void {
    this.counters.processed++;
  }

  pause(): void {
    this.accepting = false;
  }

  resume(stream: IngressSource | null, now: number): boolean {
    if (!stream || !sameSource(stream, this.source) || this.closing || this.invalidReason !== null) {
      return false;
    }
    this.openedAt = now;
    this.accepting = true;
    return true;
  }

  close(): void {
    this.accepting = false;
    this.closing = true;
  }

  stats(): RoundInboxStats {
    return { ...this.counters };
  }

  sourceLost(stream: IngressSource): void {
    if (sameSource(this.source, stream) && !this.closing) {
      this.invalidate('Connection interrupted; replay not guaranteed', true);
    }
  }

  invalidate(reason: string, unknown = false): void {
    if (this.invalidReason === null) this.invalidReason = reason;
    this.accepting = false;
    this.counters.dropped += this.queue.length;
    this.counters.unknownLoss = this.counters.unknownLoss || unknown;
    this.queue = [];
  }
}
