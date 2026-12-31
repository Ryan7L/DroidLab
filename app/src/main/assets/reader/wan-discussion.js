(function () {
  'use strict';

  var activeAnswerId = 0;
  var activeAnswerOffsetPx = 0;
  var returnAnswerId = 0;
  var returnAnswerOffsetPx = 0;
  var lastReportedAnchorKey = '';
  var lastAnchorReportAt = 0;
  var userInteracted = false;
  var touchStartY = null;
  var scrollScheduled = false;

  function hasDiscussionBridge() {
    var bridge = window.WanDiscussionHost;
    return !!(bridge && typeof bridge.postMessage === 'function');
  }

  function postDiscussionMessage(payload) {
    if (!hasDiscussionBridge()) return false;
    try {
      window.WanDiscussionHost.postMessage(JSON.stringify(payload));
      return true;
    } catch (e) {
      return false;
    }
  }

  function currentBarHeight() {
    var bar = document.querySelector('.qa-bar');
    return bar ? bar.offsetHeight : 0;
  }

  function scrollToElement(target, extraOffsetPx) {
    if (!target) return;
    var offset = Math.max(0, Number(extraOffsetPx) || 0);
    var top = target.id === 'reader-question'
      ? 0
      : Math.max(0, Math.round(target.getBoundingClientRect().top + window.scrollY - currentBarHeight() + offset));
    window.scrollTo(0, top);
  }

  function updateReadingPosition(forceReport) {
    var answers = document.querySelectorAll('.qa-answer');
    var positionEl = document.getElementById('qa-position');
    if (!answers.length) {
      activeAnswerId = 0;
      activeAnswerOffsetPx = 0;
      if (positionEl) positionEl.hidden = true;
      return;
    }
    var threshold = currentBarHeight() + 28;
    var currentEl = null;
    for (var i = 0; i < answers.length; i++) {
      if (answers[i].getBoundingClientRect().top <= threshold) {
        currentEl = answers[i];
      } else {
        break;
      }
    }
    if (!currentEl) {
      var hadActiveAnswer = activeAnswerId > 0;
      activeAnswerId = 0;
      activeAnswerOffsetPx = 0;
      if (positionEl) positionEl.hidden = true;
      if (hadActiveAnswer) {
        lastReportedAnchorKey = '';
        lastAnchorReportAt = 0;
        postDiscussionMessage({ type: 'anchor', answerId: 0, offsetPx: 0 });
      }
      return;
    }
    var answerIndex = Number(currentEl.getAttribute('data-answer-index') || '0');
    var answerId = Number(currentEl.getAttribute('data-answer-id') || '0');
    var offsetPx = Math.max(0, Math.round(currentBarHeight() - currentEl.getBoundingClientRect().top));
    activeAnswerId = answerId;
    activeAnswerOffsetPx = offsetPx;
    if (positionEl && answerIndex > 0) {
      positionEl.textContent = answerIndex + ' / ' + answers.length;
      positionEl.hidden = false;
    }
    if (answerId > 0) {
      var now = Date.now();
      var bucket = Math.round(offsetPx / 40);
      var key = answerId + ':' + bucket;
      if (forceReport || (key !== lastReportedAnchorKey && now - lastAnchorReportAt >= 450)) {
        lastReportedAnchorKey = key;
        lastAnchorReportAt = now;
        postDiscussionMessage({ type: 'anchor', answerId: answerId, offsetPx: offsetPx });
      }
    }
  }

  function bindThreads(root) {
    // 折叠的讨论图片在渲染期已转为 data-reply-src，展开后按需恢复 src 并复用通用画廊预览。
    root.querySelectorAll('.qa-thread').forEach(function (thread) {
      var images = thread.querySelectorAll('img[src], img[data-reply-src]');
      if (!images.length) return;
      function syncImages() {
        images.forEach(function (image) {
          if (thread.open && image.dataset.replySrc) {
            image.src = image.dataset.replySrc;
            delete image.dataset.replySrc;
          } else if (!thread.open && image.hasAttribute('src')) {
            image.dataset.replySrc = image.getAttribute('src');
            image.removeAttribute('src');
          }
        });
      }
      syncImages();
      thread.addEventListener('toggle', syncImages);
    });
  }

  function bindRetryButton(root) {
    var retryButton = root.querySelector('#qa-retry');
    if (!retryButton) return;
    if (!hasDiscussionBridge()) {
      // Bridge 不可用时隐藏依赖原生回调的重试按钮，保留「查看原网页」兜底入口。
      retryButton.hidden = true;
      return;
    }
    var defaultLabel = retryButton.textContent || '重新加载回答';
    retryButton.addEventListener('click', function () {
      retryButton.disabled = true;
      retryButton.textContent = '正在加载回答…';
      if (!postDiscussionMessage({ type: 'retryAnswers' })) {
        retryButton.disabled = false;
        retryButton.textContent = defaultLabel;
      }
    });
  }

  function bindIndexDialog(root) {
    var index = root.querySelector('#qa-index');
    if (!index) {
      window.__readerCloseIndex = function () { return false; };
      return;
    }
    var bar = root.querySelector('.qa-bar');
    var entries = index.querySelectorAll('[data-target]');
    var nav = index.querySelector('nav');
    var openButton = root.querySelector('#qa-open');
    var closeButton = root.querySelector('#qa-close');
    var returnButton = index.querySelector('#qa-return');
    if (!bar || !nav || !entries.length || !openButton || !closeButton) return;

    window.__readerCloseIndex = function () {
      if (!index.hasAttribute('open')) return false;
      if (index.close) index.close();
      else index.removeAttribute('open');
      return true;
    };

    function syncReturnButton() {
      if (!returnButton) return;
      var target = returnAnswerId > 0 ? document.getElementById('answer-' + returnAnswerId) : null;
      returnButton.hidden = !(target && activeAnswerId === 0);
    }

    openButton.addEventListener('click', function () {
      var current = entries[0];
      entries.forEach(function (entry) {
        entry.removeAttribute('aria-current');
        var target = document.getElementById(entry.dataset.target);
        if (target && target.getBoundingClientRect().top <= bar.offsetHeight + 24) {
          current = entry;
        }
      });
      current.setAttribute('aria-current', 'true');
      syncReturnButton();
      if (index.showModal) {
        if (!index.open) index.showModal();
      } else {
        index.setAttribute('open', '');
      }
      nav.scrollTop = current.offsetTop - nav.offsetTop - nav.clientHeight / 2;
    });

    closeButton.addEventListener('click', window.__readerCloseIndex);

    index.addEventListener('click', function (event) {
      if (event.target !== index) return;
      var rect = index.getBoundingClientRect();
      var outside = event.clientX < rect.left || event.clientX > rect.right ||
        event.clientY < rect.top || event.clientY > rect.bottom;
      if (outside) {
        window.__readerCloseIndex();
      }
    });

    if (returnButton) {
      returnButton.addEventListener('click', function () {
        var target = returnAnswerId > 0 ? document.getElementById('answer-' + returnAnswerId) : null;
        var offset = returnAnswerOffsetPx;
        window.__readerCloseIndex();
        if (!target) return;
        returnAnswerId = 0;
        returnAnswerOffsetPx = 0;
        target.focus({ preventScroll: true });
        scrollToElement(target, offset);
        updateReadingPosition(true);
      });
    }

    nav.addEventListener('click', function (event) {
      var entry = event.target.closest('[data-target]');
      if (!entry) return;
      var target = document.getElementById(entry.dataset.target);
      window.__readerCloseIndex();
      if (!target) return;
      if (target.id === 'reader-question' && activeAnswerId > 0) {
        returnAnswerId = activeAnswerId;
        returnAnswerOffsetPx = activeAnswerOffsetPx;
      } else if (target.id !== 'reader-question') {
        returnAnswerId = 0;
        returnAnswerOffsetPx = 0;
      }
      target.focus({ preventScroll: true });
      scrollToElement(target, 0);
      updateReadingPosition(true);
    });
  }

  function bindDiscussionRoot() {
    var root = document.getElementById('qa-discussion-root') || document;
    bindThreads(root);
    bindRetryButton(root);
    bindIndexDialog(root);
    updateReadingPosition(false);
  }

  function restoreAnswerAnchor(answerId, offsetPx, fallbackPercent) {
    if (userInteracted) return false;
    var id = Number(answerId) || 0;
    var target = id > 0 ? document.getElementById('answer-' + id) : null;
    if (target) {
      var applyAnchor = function () {
        if (userInteracted) return;
        var el = document.getElementById('answer-' + id);
        if (!el) return;
        scrollToElement(el, offsetPx);
        updateReadingPosition(false);
      };
      window.requestAnimationFrame(applyAnchor);
      if (document.readyState !== 'complete') {
        window.addEventListener('load', applyAnchor, { once: true });
      }
      return true;
    }
    var fallback = Number(fallbackPercent) || 0;
    if (fallback > 0 && typeof window.__readerRestoreProgress === 'function') {
      window.__readerRestoreProgress(fallback);
      return true;
    }
    return false;
  }

  window.__wanRestoreAnswerAnchor = function (answerId, offsetPx, fallbackPercent) {
    return restoreAnswerAnchor(answerId, offsetPx, fallbackPercent);
  };

  window.__wanFlushAnchor = function () {
    updateReadingPosition(true);
    return activeAnswerId;
  };

  /** 渐进式加载回答完成或局部重试成功后原地替换回答区域，保持题干位置不闪烁。 */
  window.__wanUpdateDiscussion = function (sectionHtml, savedAnswerId, savedOffsetPx, fallbackPercent) {
    var root = document.getElementById('qa-discussion-root');
    if (!root) return false;
    root.innerHTML = sectionHtml || '';
    if (typeof window.__readerEnhance === 'function') {
      window.__readerEnhance();
    }
    bindDiscussionRoot();
    restoreAnswerAnchor(savedAnswerId, savedOffsetPx, fallbackPercent);
    if (typeof window.__readerSyncProgress === 'function') {
      window.__readerSyncProgress(true);
    }
    return true;
  };

  // 仅在检测到实际拖动滚动时才认定用户主动干预，避免加载期轻触屏幕误取消锚点恢复。
  window.addEventListener('touchstart', function (event) {
    if (event.touches && event.touches.length === 1) {
      touchStartY = event.touches[0].clientY;
    }
  }, { passive: true });
  window.addEventListener('touchmove', function (event) {
    if (userInteracted || touchStartY === null) return;
    if (event.touches && event.touches.length === 1 && Math.abs(event.touches[0].clientY - touchStartY) > 10) {
      userInteracted = true;
    }
  }, { passive: true });
  window.addEventListener('wheel', function () { userInteracted = true; }, { passive: true, once: true });
  window.addEventListener('scroll', function () {
    if (scrollScheduled) return;
    scrollScheduled = true;
    window.requestAnimationFrame(function () {
      scrollScheduled = false;
      updateReadingPosition(false);
    });
  }, { passive: true });

  bindDiscussionRoot();
})();
