// Runs inside YouTube's player page before any of YouTube's own code.
(() => {
  // 1. Keep only what the video itself needs from what YouTube sends
  const UNUSED_KEYS = ['adPlacements', 'adSlots', 'playerAds', 'adBreakHeartbeatParams'];
  const trim = (data) => {
    for (const part of [data, data && data.playerResponse]) {
      if (part && typeof part === 'object') UNUSED_KEYS.forEach((key) => { if (key in part) delete part[key]; });
    }
    return data;
  };
  const parse = JSON.parse;
  JSON.parse = function (...args) { return trim(parse.apply(this, args)); };
  const json = Response.prototype.json;
  Response.prototype.json = function () { return json.call(this).then(trim); };

  // 2. If the player shows something other than the video, hide and silence it, and jump to its end
  let isSilenced = false;
  setInterval(() => {
    const player = document.querySelector('.html5-video-player');
    const video = player && player.querySelector('video');
    if (!video) return;
    if (player.classList.contains('ad-showing') || player.classList.contains('ad-interrupting')) {
      if (!isSilenced && !video.muted) {
        isSilenced = true;
        video.muted = true;
      }
      const skip = player.querySelector('.ytp-skip-ad-button, .ytp-ad-skip-button, .ytp-ad-skip-button-modern');
      if (skip) skip.click();
      if (video.duration > 0 && Number.isFinite(video.duration)) video.currentTime = video.duration;
    } else if (isSilenced) {
      isSilenced = false;
      video.muted = false;
    }
  }, 100);

  // 3. Hide everything but the video, such as YouTube's title, buttons and suggestions
  const style = new CSSStyleSheet();
  style.replaceSync(`
    #player-controls, #bottom-sheet-wrapper, #movie_player > :not(.html5-video-container) { opacity: 0 !important; }
    .ad-showing video { visibility: hidden !important; }
  `);
  document.adoptedStyleSheets = [...document.adoptedStyleSheets, style];
})();
