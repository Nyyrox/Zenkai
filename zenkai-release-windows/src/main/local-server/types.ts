export const CHROME_UA =
  "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/138.0.0.0 Safari/537.36";

export const MOBILE_WEB_UA =
  "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/154.0.0.0 Mobile Safari/537.36";

export interface HelperDub {
  id: string;
  label: string;
  selected: boolean;
  detailPath?: string;
  apiName?: string;
}

export interface HelperMatchCandidate {
  title: string;
  url: string;
  posterUrl?: string;
  year?: number | null;
  type?: string;
  subtitleTag?: string;
  qualityTag?: string;
  apiName?: string;
  score?: number;
  selected?: boolean;
}

export interface HelperStream {
  quality: string;
  label?: string;
  audioLang?: string;
  resolutionNum?: number;
  format: string;
  size?: number | null;
  sizeLabel?: string | null;
  duration?: number | null;
  streamUrl: string;
  downloadUrl: string;
  downloadFileName?: string;
  headers: Record<string, string>;
}

export interface HelperSubtitle {
  id: string;
  label: string;
  language: string;
  url: string;
  source: string;
}

export interface HelperStreamResult {
  success: boolean;
  server: string;
  title: string;
  subjectId?: string;
  streamUrl: string;
  downloadUrl?: string;
  downloadFileName?: string;
  quality: string;
  format: string;
  duration?: number | null;
  dubs: HelperDub[];
  streams: HelperStream[];
  subtitles: HelperSubtitle[];
  headers: Record<string, string>;
  referer: string;
  matches?: HelperMatchCandidate[];
  matchedItem?: {
    title: string;
    url: string;
    apiName?: string;
    episodeLabel?: string;
    dubStatus?: string;
  };
  error?: string;
}

export interface ExtractedVideoLink {
  source: string;
  label: string;
  url: string;
  qualityLabel: string;
  resolutionNum: number;
  format: string;
  headers: Record<string, string>;
  isSeekable: boolean;
  responseMs: number;
}

export interface LocalServerStats {
  running: boolean;
  port: number;
  url: string;
  lanIp: string | null;
  lanUrl: string | null;
  requestsServed: number;
  activeStreams: number;
  lastActivity: string;
  tokenCached: boolean;
  tokenExpiresAt: number;
}
