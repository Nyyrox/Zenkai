import { describe, expect, it } from "vitest";
import {
  extractDirectStreamsFromHtmlText,
  isKnownEmbedHost,
} from "../../src/main/local-server/cloudstream-extractor";
import { isKnownSinkholeIp, markBadHostIp } from "../../src/main/local-server/doh-dns";

describe("DoH DNS & CS3 SSR extraction", () => {
  it("flags regional ISP sinkholes and private IPs while permitting public CDN IPs", () => {
    expect(isKnownSinkholeIp("49.44.79.236")).toBe(true);
    expect(isKnownSinkholeIp("127.0.0.1")).toBe(true);
    expect(isKnownSinkholeIp("10.0.0.1")).toBe(true);
    expect(isKnownSinkholeIp("104.16.4.81")).toBe(false);
    expect(isKnownSinkholeIp("88.80.24.7")).toBe(false);

    // Ensure markBadHostIp handles valid and invalid inputs without throwing
    markBadHostIp("example.com", "104.16.4.81");
    markBadHostIp("example.com", "not-an-ip");
  });

  it("identifies known embed hosters separately from direct extensionless hosts", () => {
    expect(isKnownEmbedHost("https://streamtape.com/e/abcd123")).toBe(true);
    expect(isKnownEmbedHost("https://hubcloud.foo/drive/123")).toBe(true);
    expect(isKnownEmbedHost("https://vi.xhspot.com/PeZQQMiP")).toBe(false);
    expect(isKnownEmbedHost("https://www.porntrex.com/get_file/6/abc/")).toBe(false);
  });

  it("extracts SSR progressive MP4 and preload HLS while skipping thumb preview loops", () => {
    const html = `
      <html>
        <head>
          <link rel="preload" href="https://video-nss-b.xhmediacdn.com/tok/multi=256x144:144p:,1920x1080:1080p:/031/_TPL_.av1.mp4.m3u8" as="fetch">
        </head>
        <body>
          <div class="thumb-list">
            <img data-src="https://thumb-v2.xhmediacdn.com/a/abc/526x298.94.t.mp4" />
            <video src="https://cdn.example.net/thumbs/preview.mp4"></video>
          </div>
          <script>
            window.fallback = "https:\\/\\/video5.xhmediacdn.com\\/key=xyz\\/031\\/480p.h264.mp4";
          </script>
        </body>
      </html>
    `;

    const links = extractDirectStreamsFromHtmlText(
      html,
      "https://vi.xhspot.com/videos/sample-video-xh123",
      "Xhamster",
      "https://vi.xhspot.com/videos/sample-video-xh123",
    );

    expect(links.length).toBe(2);
    expect(links[0].url).toBe("https://video5.xhmediacdn.com/key=xyz/031/480p.h264.mp4");
    expect(links[0].format).toBe("mp4");
    expect(links[0].qualityLabel).toBe("480p");
    expect(links[0].headers.Referer).toBe("https://vi.xhspot.com/");

    expect(links[1].url).toContain("_TPL_.av1.mp4.m3u8");
    expect(links[1].format).toBe("hls");
  });
});
