/* Cobweb Curtain — applies per-site hidden-element CSS rules safely. */
(function (css) {
  try {
    var id = '__cobweb_curtain_style';
    var style = document.getElementById(id);
    if (!style) {
      style = document.createElement('style');
      style.id = id;
      (document.head || document.documentElement).appendChild(style);
    }
    style.textContent = css || '';
  } catch (e) {}
});
