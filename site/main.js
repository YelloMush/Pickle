// Fades sections in as they scroll into view. Without JS (or with reduced motion) everything is simply shown.
(() => {
  const items = document.querySelectorAll(".reveal");
  if (!("IntersectionObserver" in window) || matchMedia("(prefers-reduced-motion: reduce)").matches) {
    items.forEach((el) => el.classList.remove("reveal"));
    return;
  }
  const seen = new IntersectionObserver((entries) => {
    for (const e of entries) {
      if (e.isIntersecting) {
        e.target.classList.add("in");
        seen.unobserve(e.target);
      }
    }
  }, { rootMargin: "0px 0px -10% 0px" });
  items.forEach((el) => seen.observe(el));
})();
