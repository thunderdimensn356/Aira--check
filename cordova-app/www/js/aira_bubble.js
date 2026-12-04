/**
 * AIRA Assistant Bubble Controller
 * Controls the native floating assistant avatar.
 */

(function () {
  'use strict';

  const STATES = [
    'idle',
    'thinking',
    'listening',
    'speaking'
  ];

  const AiraBubble = {

    initialized: false,
    visible: false,
    currentState: 'idle',
    permissionPending: false,

    nativeAvailable() {
      return !!(
        window.AiraNative &&
        typeof window.AiraNative.showAssistantBubble === 'function' &&
        typeof window.AiraNative.hideAssistantBubble === 'function' &&
        typeof window.AiraNative.setAssistantBubbleState === 'function'
      );
    },

    init() {
      if (this.initialized) return true;

      if (!this.nativeAvailable()) {
        console.warn('[AiraBubble] Native bridge unavailable.');
        return false;
      }

      this.initialized = true;

      this.setState('idle');

      this.syncVisibility();

      document.addEventListener(
        'resume',
        () => this.onResume(),
        false
      );

      document.addEventListener(
        'deviceready',
        () => this.syncVisibility(),
        false
      );

      console.log('[AiraBubble] Initialized.');

      return true;
    },

    syncVisibility() {
      try {
        if (!this.nativeAvailable()) return false;

        if (
          typeof AiraNative.canDrawOverlays !== 'function' ||
          !AiraNative.canDrawOverlays()
        ) {
          this.permissionPending = true;
          this.visible = false;
          return false;
        }

        this.permissionPending = false;

        const result = AiraNative.showAssistantBubble();

        if (result === true) {
          this.visible = true;
          this.setState(this.currentState);
          return true;
        }

        this.visible = false;
        return false;

      } catch (e) {
        console.error('[AiraBubble] Visibility sync:', e);
        return false;
      }
    },

    onResume() {
      if (!this.initialized) return;

      if (this.permissionPending) {
        this.syncVisibility();
      }
    },

    show() {
      try {
        if (!this.nativeAvailable()) return false;

        if (
          typeof AiraNative.canDrawOverlays === 'function' &&
          !AiraNative.canDrawOverlays()
        ) {
          this.permissionPending = true;
          AiraNative.openOverlaySettings();
          return false;
        }

        const result = AiraNative.showAssistantBubble();

        this.visible = result === true;
        this.permissionPending = false;

        if (this.visible) {
          this.setState(this.currentState);
        }

        return this.visible;

      } catch (e) {
        console.error('[AiraBubble] Show:', e);
        return false;
      }
    },

    hide() {
      try {
        if (!this.nativeAvailable()) return false;

        const result = AiraNative.hideAssistantBubble();

        if (result === true) {
          this.visible = false;
        }

        return result === true;

      } catch (e) {
        console.error('[AiraBubble] Hide:', e);
        return false;
      }
    },

    setState(state) {
      if (!STATES.includes(state)) {
        console.warn('[AiraBubble] Invalid state:', state);
        return false;
      }

      this.currentState = state;

      try {
        if (!this.nativeAvailable()) return false;

        AiraNative.setAssistantBubbleState(state);
        return true;

      } catch (e) {
        console.error('[AiraBubble] State:', e);
        return false;
      }
    },

    getState() {
      return this.currentState;
    },

    isVisible() {
      try {
        if (
          this.nativeAvailable() &&
          typeof AiraNative.isAssistantBubbleVisible === 'function'
        ) {
          this.visible = AiraNative.isAssistantBubbleVisible();
        }
      } catch (e) {
        console.warn('[AiraBubble] Visibility check:', e);
      }

      return this.visible;
    }
  };

  window.AiraBubble = AiraBubble;

})();
