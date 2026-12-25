// PEKO web -> Android companion bridge.
// Example: PekoFocus.start(), PekoFocus.pause(), PekoFocus.resume(), PekoFocus.stop()
window.PekoFocus = (() => {
  const send = (action) => {
    if (!/Android/i.test(navigator.userAgent)) return false;
    window.location.href = `intent://${action}#Intent;scheme=peko;package=app.peko.focus;end`;
    return true;
  };
  return {
    start: () => send("focus/start"),
    pause: () => send("focus/pause"),
    resume: () => send("focus/resume"),
    skip: () => send("focus/skip"),
    stop: () => send("focus/stop")
  };
})();
