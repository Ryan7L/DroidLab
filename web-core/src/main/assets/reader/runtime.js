(function () {
  'use strict';

  function postMessage(payload) {
    var bridge = window.ReaderHost;
    if (!bridge || typeof bridge.postMessage !== 'function') return false;
    try {
      bridge.postMessage(JSON.stringify(payload));
      return true;
    } catch (e) {
      return false;
    }
  }

  function copyCode(text, button) {
    var bridge = window.ReaderHost;
    if (bridge && typeof bridge.postMessage === 'function') {
      postMessage({ type: 'copyCode', text: text });
      flashButton(button, '已复制');
      return;
    }
    if (navigator.clipboard && typeof navigator.clipboard.writeText === 'function') {
      navigator.clipboard.writeText(text).then(
        function () { flashButton(button, '已复制'); },
        function () { flashButton(button, '请长按选择'); }
      );
    } else {
      flashButton(button, '请长按选择');
    }
  }

  function flashButton(button, label) {
    if (!button) return;
    var original = button.getAttribute('data-label') || '复制代码';
    var timer = Number(button.getAttribute('data-timer') || '0');
    if (timer) window.clearTimeout(timer);
    button.textContent = label;
    button.setAttribute('data-timer', String(window.setTimeout(function () {
      button.textContent = original;
      button.removeAttribute('data-timer');
    }, 1400)));
  }

  function languageOf(code) {
    var language = code.getAttribute('data-lang');
    if (!language) return '';
    language = language.toLowerCase();
    var hljs = window.hljs;
    if (hljs && typeof hljs.getLanguage === 'function' && hljs.getLanguage(language)) {
      if (code.className.indexOf('language-') === -1) {
        code.className += ' language-' + language;
      }
      return language;
    }
    return language;
  }

  function findNearestHeading(node) {
    var cursor = node;
    while (cursor && cursor !== document.body) {
      var prev = cursor.previousElementSibling;
      while (prev) {
        if (/^H[1-6]$/.test(prev.tagName)) {
          return (prev.textContent || '').trim();
        }
        prev = prev.previousElementSibling;
      }
      cursor = cursor.parentElement;
    }
    return '';
  }

  function enhanceCodeBlocks() {
    var codeBlocks = document.querySelectorAll('.reader-content pre > code');
    Array.prototype.forEach.call(codeBlocks, function (code) {
      var language = languageOf(code);
      if (window.hljs && typeof window.hljs.highlightElement === 'function') {
        try {
          window.hljs.highlightElement(code);
        } catch (e) {
          // 高亮失败不影响代码本身展示与复制。
        }
      }

      var pre = code.parentElement;
      if (!pre || pre.parentElement && pre.parentElement.className.indexOf('reader-code-block') !== -1) {
        return;
      }
      var wrapper = document.createElement('div');
      wrapper.className = 'reader-code-block';
      var head = document.createElement('div');
      head.className = 'reader-code-head';
      var label = document.createElement('span');
      label.textContent = language || 'code';

      var actions = document.createElement('div');
      actions.className = 'reader-code-actions';

      var previewButton = document.createElement('button');
      previewButton.type = 'button';
      previewButton.className = 'reader-code-action';
      previewButton.textContent = '全屏查看';
      previewButton.setAttribute('aria-label', '全屏查看代码');
      previewButton.addEventListener('click', function () {
        postMessage({
          type: 'openCode',
          code: code.textContent || '',
          language: language || '',
          title: findNearestHeading(wrapper)
        });
      });

      var copyButton = document.createElement('button');
      copyButton.type = 'button';
      copyButton.className = 'reader-copy-button';
      copyButton.textContent = '复制代码';
      copyButton.setAttribute('data-label', '复制代码');
      copyButton.setAttribute('aria-label', '复制代码');
      copyButton.addEventListener('click', function () {
        copyCode(code.textContent || '', copyButton);
      });

      actions.appendChild(previewButton);
      actions.appendChild(copyButton);
      head.appendChild(label);
      head.appendChild(actions);
      wrapper.appendChild(head);
      pre.parentNode.insertBefore(wrapper, pre);
      wrapper.appendChild(pre);
    });
  }

  function captionOfImage(image) {
    var figure = image.closest ? image.closest('figure') : null;
    if (figure) {
      var figcaption = figure.querySelector('figcaption');
      if (figcaption) {
        var text = (figcaption.textContent || '').trim();
        if (text) return text;
      }
    }
    return (image.getAttribute('title') || '').trim();
  }

  function enhanceImages() {
    var nodes = document.querySelectorAll('.reader-content img');
    var list = Array.prototype.slice.call(nodes);
    list.forEach(function (image) {
      if (image.getAttribute('data-reader-img-bound') === '1') return;
      image.setAttribute('data-reader-img-bound', '1');
      image.style.cursor = 'zoom-in';
      image.addEventListener('click', function () {
        var clickedSrc = image.currentSrc || image.src || image.getAttribute('src');
        if (!clickedSrc) return;

        var currentList = Array.prototype.slice.call(document.querySelectorAll('.reader-content img'));
        var items = [];
        var clickedIndex = -1;
        currentList.forEach(function (img) {
          var src = img.currentSrc || img.src || img.getAttribute('src');
          if (!src) return;
          if (img === image && clickedIndex === -1) {
            clickedIndex = items.length;
          }
          items.push({
            url: src,
            alt: (img.getAttribute('alt') || '').trim(),
            caption: captionOfImage(img)
          });
        });

        if (clickedIndex === -1) {
          clickedIndex = 0;
          items = [{
            url: clickedSrc,
            alt: (image.getAttribute('alt') || '').trim(),
            caption: captionOfImage(image)
          }];
        }

        var rect = image.getBoundingClientRect ? image.getBoundingClientRect() : null;
        var rectPayload = rect && rect.width > 0 && rect.height > 0 ? {
          left: rect.left,
          top: rect.top,
          width: rect.width,
          height: rect.height,
          viewportWidth: window.innerWidth || 0,
          viewportHeight: window.innerHeight || 0
        } : null;

        postMessage({
          type: 'openImage',
          url: clickedSrc,
          index: clickedIndex,
          images: items,
          rect: rectPayload
        });
      });
    });
  }

  var userTouchedScroll = false;
  var lastEmittedPercent = -1;

  function computeProgress() {
    var doc = document.documentElement;
    var body = document.body;
    var scrollHeight = Math.max(
      doc ? (doc.scrollHeight || 0) : 0,
      body ? (body.scrollHeight || 0) : 0
    );
    var viewportHeight = (doc && doc.clientHeight) || window.innerHeight || 0;
    if (viewportHeight <= 0 || scrollHeight <= 0) return null;
    var max = Math.max(0, scrollHeight - viewportHeight);
    if (max <= 2) {
      return { percent: 1, isShort: true };
    }
    var scrollTop = Math.max(
      window.scrollY || 0,
      window.pageYOffset || 0,
      doc ? (doc.scrollTop || 0) : 0,
      body ? (body.scrollTop || 0) : 0
    );
    if (scrollTop >= max - 2) {
      return { percent: 1, isShort: false };
    }
    return { percent: Math.min(1, Math.max(0, scrollTop / max)), isShort: false };
  }

  function reportProgress(allowShortComplete, force) {
    var state = computeProgress();
    if (!state) return;
    if (state.isShort && !allowShortComplete) return;
    var rounded = Math.round(state.percent * 1000) / 1000;
    if (!force && rounded === lastEmittedPercent) return;
    lastEmittedPercent = rounded;
    postMessage({ type: 'progress', percent: state.percent });
  }

  function applyScrollPercent(percent) {
    if (userTouchedScroll) return;
    var clamped = Math.min(1, Math.max(0, Number(percent) || 0));
    if (clamped <= 0) return;
    var doc = document.documentElement;
    var body = document.body;
    var scrollHeight = Math.max(
      doc ? (doc.scrollHeight || 0) : 0,
      body ? (body.scrollHeight || 0) : 0
    );
    var viewportHeight = (doc && doc.clientHeight) || window.innerHeight || 0;
    var max = Math.max(0, scrollHeight - viewportHeight);
    if (max > 2) {
      window.scrollTo(0, Math.round(max * clamped));
    }
    reportProgress(document.readyState === 'complete', true);
  }

  window.__readerRestoreProgress = function (percent) {
    var clamped = Math.min(1, Math.max(0, Number(percent) || 0));
    if (clamped <= 0) return;
    window.requestAnimationFrame(function () {
      applyScrollPercent(clamped);
    });
    if (document.readyState !== 'complete') {
      window.addEventListener('load', function () {
        applyScrollPercent(clamped);
      }, { once: true });
    }
  };

  window.__readerSyncProgress = function (allowShortComplete) {
    var allowShort = allowShortComplete !== false && document.readyState === 'complete';
    window.requestAnimationFrame(function () {
      reportProgress(allowShort, true);
    });
  };

  function setupProgress() {
    var last = 0;
    var scheduled = false;
    var trailingTimer = 0;
    var resizeTimer = 0;
    var THROTTLE_MS = 80;

    function clearTrailing() {
      if (trailingTimer) {
        window.clearTimeout(trailingTimer);
        trailingTimer = 0;
      }
    }

    function emitNow(allowShort, force) {
      clearTrailing();
      last = Date.now();
      reportProgress(allowShort, force);
    }

    function scheduleSettledReport(force) {
      if (resizeTimer) window.clearTimeout(resizeTimer);
      resizeTimer = window.setTimeout(function () {
        resizeTimer = 0;
        window.requestAnimationFrame(function () {
          reportProgress(document.readyState === 'complete', !!force);
        });
      }, 60);
    }

    window.addEventListener('touchstart', function () {
      userTouchedScroll = true;
    }, { passive: true, once: true });
    window.addEventListener('wheel', function () {
      userTouchedScroll = true;
    }, { passive: true, once: true });
    window.addEventListener('scroll', function () {
      if (scheduled) return;
      scheduled = true;
      window.requestAnimationFrame(function () {
        scheduled = false;
        var state = computeProgress();
        if (!state) return;
        // 滑至顶部或底部立即同步，避免节流吞掉最终 100%/0% 位置。
        if (state.percent >= 1 || state.percent <= 0) {
          emitNow(false, false);
          return;
        }
        var now = Date.now();
        var elapsed = now - last;
        if (elapsed >= THROTTLE_MS) {
          emitNow(false, false);
        } else if (!trailingTimer) {
          trailingTimer = window.setTimeout(function () {
            trailingTimer = 0;
            emitNow(false, false);
          }, THROTTLE_MS - elapsed);
        }
      });
    }, { passive: true });
    window.addEventListener('scrollend', function () {
      emitNow(document.readyState === 'complete', false);
    }, { passive: true });
    window.addEventListener('resize', function () {
      scheduleSettledReport(false);
    }, { passive: true });

    if (typeof window.ResizeObserver === 'function' && document.documentElement) {
      try {
        var ro = new window.ResizeObserver(function () {
          scheduleSettledReport(false);
        });
        ro.observe(document.documentElement);
      } catch (e) {
        // 忽略低版本内核异常。
      }
    }

    function reportAfterSettled() {
      window.requestAnimationFrame(function () {
        reportProgress(true, true);
      });
    }
    if (document.readyState === 'complete') {
      reportAfterSettled();
    } else {
      window.addEventListener('load', reportAfterSettled, { once: true });
    }
  }

  window.__readerEnhance = function () {
    enhanceCodeBlocks();
    enhanceImages();
  };

  function init() {
    enhanceCodeBlocks();
    enhanceImages();
    setupProgress();
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }
})();
