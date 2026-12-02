
/**
 * study.js — AIRA Study Focus Engine
 * Phase 1: Focus timer + break
 * Phase 3: Native floating Study Bubble integration
 */

const AiraStudy = {

  active: false,
  onBreak: false,
  mode: 'normal',

  totalSec: 0,
  leftSec: 0,
  breakLeftSec: 0,

  tickTimer: null,
  startedAt: 0,

  // ─── Native Study Bubble ────────────────────────────────

  bubbleAvailable() {
    return !!(
      window.AiraNative &&
      typeof AiraNative.showStudyBubble === 'function'
    );
  },

  showBubble() {
    try {
      if (!this.bubbleAvailable()) return false;
      return AiraNative.showStudyBubble() === true;
    } catch (e) {
      console.error('[AiraStudy] Bubble show:', e);
      return false;
    }
  },

  hideBubble() {
    try {
      if (!this.bubbleAvailable()) return false;
      return AiraNative.hideStudyBubble() === true;
    } catch (e) {
      console.error('[AiraStudy] Bubble hide:', e);
      return false;
    }
  },

  updateBubble() {
    try {
      if (!this.bubbleAvailable()) return false;

      const title = this.onBreak
        ? 'AIRA BREAK'
        : 'AIRA FOCUS';

      const timer = this.fmt(
        this.onBreak ? this.breakLeftSec : this.leftSec
      );

      const status = this.onBreak
        ? 'Take a short break'
        : 'Stay focused';

      return AiraNative.updateStudyBubble(
        title,
        timer,
        status
      ) === true;

    } catch (e) {
      console.error('[AiraStudy] Bubble update:', e);
      return false;
    }
  },

  syncBubble() {
    if (!this.active) {
      this.hideBubble();
      return;
    }

    this.showBubble();
    this.updateBubble();
  },

  // ─── Start Study ────────────────────────────────────────

  /**
   * minutes: default 25
   * force: true = restart existing timer
   */

  start(minutes, force) {

    let m = parseInt(minutes, 10);

    if (!m || m < 1) m = 25;
    if (m > 180) m = 180;

    if (this.active && !force) {

      this.syncBubble();

      if (this.onBreak) {
        return {
          ok: true,
          already: true,
          msg:
            'Study pehle se ON (abhi BREAK). Focus bacha: ' +
            this.fmt(this.leftSec) +
            '. Break bacha: ' +
            this.fmt(this.breakLeftSec) +
            '. Naya timer: "study band" phir "study 25".'
        };
      }

      return {
        ok: true,
        already: true,
        msg:
          'Study pehle se ON — bacha ' +
          this.fmt(this.leftSec) +
          ' / ' +
          this.fmt(this.totalSec) +
          '. Naya timer chahiye to pehle "study band", phir "study 25".'
      };
    }

    this.stopTick();

    this.active = true;
    this.onBreak = false;

    this.totalSec = m * 60;
    this.leftSec = this.totalSec;
    this.breakLeftSec = 0;

    this.startedAt = Date.now();

    this.syncBubble();
    this.startTick();

    return {
      ok: true,
      minutes: m,
      msg:
        'Study mode ON — ' +
        m +
        ' min. Break: "break". Band: "study band".'
    };
  },

  // ─── Break ──────────────────────────────────────────────

  break(minutes) {

    if (!this.active) {
      return {
        ok: false,
        msg: 'Pehle study start karo.'
      };
    }

    let m = parseInt(minutes, 10);

    if (!m || m < 1) m = 5;
    if (m > 60) m = 60;

    this.onBreak = true;
    this.breakLeftSec = m * 60;

    this.updateBubble();

    return {
      ok: true,
      minutes: m,
      msg:
        'Break ' +
        m +
        ' min. Padhai: "break khatam" / "study resume".'
    };
  },

  // ─── End Break ──────────────────────────────────────────

  endBreak() {

    if (!this.active) {
      return {
        ok: false,
        msg: 'Study session active nahi.'
      };
    }

    if (!this.onBreak) {
      return {
        ok: false,
        msg: 'Abhi break par nahi ho.'
      };
    }

    this.onBreak = false;
    this.breakLeftSec = 0;

    this.updateBubble();

    return {
      ok: true,
      msg:
        'Break khatam — focus wapas. Bacha: ' +
        this.fmt(this.leftSec)
    };
  },

  // ─── Stop Study ─────────────────────────────────────────

  stop() {

    const was = this.active;
    const focused = this.totalSec - this.leftSec;

    this.stopTick();

    this.active = false;
    this.onBreak = false;

    this.leftSec = 0;
    this.breakLeftSec = 0;
    this.totalSec = 0;

    this.hideBubble();

    if (!was) {
      return {
        ok: true,
        msg: 'Study pehle se off.'
      };
    }

    return {
      ok: true,
      msg:
        'Study band. Focus kiya ~' +
        this.fmt(Math.max(0, focused)) +
        '.'
    };
  },

  // ─── Status ─────────────────────────────────────────────

  status() {

    if (!this.active) {
      return {
        ok: true,
        msg:
          'Study off. Start: "study 25" / "padhai start".'
      };
    }

    this.updateBubble();

    if (this.onBreak) {
      return {
        ok: true,
        msg:
          'Break par — bacha ' +
          this.fmt(this.breakLeftSec) +
          '. Focus bacha: ' +
          this.fmt(this.leftSec)
      };
    }

    return {
      ok: true,
      msg:
        'Focus chal raha — bacha ' +
        this.fmt(this.leftSec) +
        ' / ' +
        this.fmt(this.totalSec)
    };
  },

  // ─── Time Formatter ─────────────────────────────────────

  fmt(sec) {

    sec = Math.max(0, Math.floor(sec));

    const m = Math.floor(sec / 60);
    const s = sec % 60;

    return (
      m +
      ':' +
      (s < 10 ? '0' : '') +
      s
    );
  },

  // ─── Timer Engine ───────────────────────────────────────

  startTick() {

    this.stopTick();

    this.tickTimer = setInterval(
      () => this.tick(),
      1000
    );
  },

  stopTick() {

    if (this.tickTimer) {
      clearInterval(this.tickTimer);
      this.tickTimer = null;
    }
  },

  tick() {

    if (!this.active) return;

    if (this.onBreak) {

      if (this.breakLeftSec > 0) {
        this.breakLeftSec -= 1;
      }

      this.updateBubble();

      if (this.breakLeftSec <= 0) {

        this.onBreak = false;
        this.breakLeftSec = 0;

        this.updateBubble();

        this.notify(
          'Break khatam — wapas focus. Bacha ' +
          this.fmt(this.leftSec)
        );
      }

      return;
    }

    if (this.leftSec > 0) {
      this.leftSec -= 1;
    }

    this.updateBubble();

    if (this.leftSec <= 0) {

      this.leftSec = 0;
      this.active = false;

      this.stopTick();
      this.hideBubble();

      this.notify(
        'Session complete. ' +
        this.fmt(this.totalSec) +
        ' focus. Rest le lo.'
      );
    }
  },

  // ─── Notifications ──────────────────────────────────────

  notify(text) {

    try {

      if (
        window.AiraUI &&
        typeof AiraUI.addMessage === 'function'
      ) {
        AiraUI.addMessage(text, false);
      }

      if (
        window.AiraChat &&
        typeof AiraChat.speak === 'function'
      ) {
        AiraChat.speak(text);
      }

    } catch (e) {
      console.error('[AiraStudy] Notification:', e);
    }
  },

  // ─── Gemini / Fast-path Actions ─────────────────────────

  runAction(name, arg) {

    const a = (name || '').toUpperCase().trim();

    if (a === 'STUDY_START') {
      return this.start(arg || 25, false);
    }

    if (a === 'STUDY_RESTART') {
      return this.start(arg || 25, true);
    }

    if (a === 'BREAK') {
      return this.break(arg || 5);
    }

    if (
      a === 'BREAK_END' ||
      a === 'STUDY_RESUME'
    ) {
      return this.endBreak();
    }

    if (
      a === 'STUDY_END' ||
      a === 'STUDY_STOP'
    ) {
      return this.stop();
    }

    if (
      a === 'FOCUS_STATUS' ||
      a === 'STUDY_STATUS'
    ) {
      return this.status();
    }

    return {
      ok: false,
      msg: 'Unknown study action: ' + a
    };
  }
};

window.AiraStudy = AiraStudy;
