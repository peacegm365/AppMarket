/* AppMarket 落地页 · 交互脚本（无依赖） */
(function () {
  'use strict';

  /* ---------- 主题切换（记忆到 localStorage） ---------- */
  var root = document.documentElement;
  var stored = null;
  try { stored = localStorage.getItem('appmarket-theme'); } catch (e) { /* 隐私模式忽略 */ }
  if (stored === 'light' || stored === 'dark') {
    root.setAttribute('data-theme', stored);
  } else if (window.matchMedia && window.matchMedia('(prefers-color-scheme: light)').matches) {
    root.setAttribute('data-theme', 'light');
  }

  var toggle = document.getElementById('theme-toggle');
  if (toggle) {
    toggle.addEventListener('click', function () {
      var next = root.getAttribute('data-theme') === 'light' ? 'dark' : 'light';
      root.setAttribute('data-theme', next);
      try { localStorage.setItem('appmarket-theme', next); } catch (e) { /* 忽略 */ }
    });
  }

  /* ---------- 滚动出现动画 ---------- */
  var targets = document.querySelectorAll('.reveal');
  if ('IntersectionObserver' in window) {
    var io = new IntersectionObserver(function (entries) {
      entries.forEach(function (entry) {
        if (entry.isIntersecting) {
          entry.target.classList.add('visible');
          io.unobserve(entry.target);
        }
      });
    }, { rootMargin: '0px 0px -8% 0px', threshold: 0.08 });
    targets.forEach(function (el) { io.observe(el); });
  } else {
    targets.forEach(function (el) { el.classList.add('visible'); });
  }

  /* ---------- 年份 ---------- */
  var year = document.getElementById('year');
  if (year) year.textContent = String(new Date().getFullYear());

  /* ---------- 下载按钮：替换成真实 Releases 直链即可 ---------- */
  var apk = document.getElementById('download-apk');
  if (apk) {
    apk.addEventListener('click', function (event) {
      if (apk.getAttribute('href') === '#') {
        event.preventDefault();
        window.alert('下载链接待配置：把 index.html 里 #download-apk 的 href 换成 Releases 里的 APK 直链即可。');
      }
    });
  }
  /* ---------- 更新日志：默认只显示开发中 + 当前版本，其余折叠 ---------- */
  var timeline = document.querySelector('.timeline');
  var tlToggle = document.querySelector('.tl-toggle');
  if (timeline && tlToggle) {
    tlToggle.addEventListener('click', function () {
      var expanded = timeline.classList.toggle('expanded');
      tlToggle.textContent = expanded ? tlToggle.dataset.closeLabel : tlToggle.dataset.openLabel;
      tlToggle.setAttribute('aria-expanded', expanded ? 'true' : 'false');
    });
  }
})();