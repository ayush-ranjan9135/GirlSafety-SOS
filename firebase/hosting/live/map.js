'use strict';
// A small street map: tiles, one person and the circle they are in. No library, so nothing else sees the position
// except the server of the map pictures, which has to know which area to draw.
const TILE = 256;
const MIN_ZOOM = 3;
const MAX_ZOOM = 19;

/** Position on a world map that is 1 wide and 1 high. */
function project(lat, lng) {
  const s = Math.sin(Math.max(-85, Math.min(85, lat)) * Math.PI / 180);
  return { x: lng / 360 + 0.5, y: 0.5 - Math.log((1 + s) / (1 - s)) / (4 * Math.PI) };
}

class StreetMap {
  constructor(box) {
    this.box = box;
    this.tiles = box.querySelector('#tiles');
    this.circle = box.querySelector('#circle');
    this.marker = box.querySelector('#marker');
    this.zoom = 16;
    this.center = null;
    this.person = null;
    /** Moves along with the person until the map is dragged. */
    this.following = true;
    this.shown = new Map();
    this.fingers = new Map();
    box.addEventListener('pointerdown', e => this.press(e));
    box.addEventListener('pointermove', e => this.move(e));
    for (const end of ['pointerup', 'pointercancel']) box.addEventListener(end, e => this.fingers.delete(e.pointerId));
    box.addEventListener('wheel', e => { e.preventDefault(); this.zoomBy(e.deltaY < 0 ? 1 : -1); }, { passive: false });
    box.querySelector('#in').addEventListener('click', () => this.zoomBy(1));
    box.querySelector('#out').addEventListener('click', () => this.zoomBy(-1));
    box.querySelector('#center').addEventListener('click', () => { this.following = true; this.center = this.person; this.draw(); });
    new ResizeObserver(() => this.draw()).observe(box);
  }

  setPerson(lat, lng, accuracy, old) {
    this.person = project(lat, lng);
    this.metersPerWorld = 40075016.7 * Math.cos(lat * Math.PI / 180);
    this.accuracy = accuracy;
    this.marker.classList.toggle('old', old);
    if (this.following || !this.center) this.center = this.person;
    this.draw();
  }

  clear() {
    this.person = this.center = null;
    this.following = true;
    this.shown.clear();
    this.tiles.replaceChildren();
    this.marker.hidden = this.circle.hidden = true;
  }

  zoomBy(steps) {
    this.zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, this.zoom + steps));
    this.draw();
  }

  press(event) {
    if (event.target.closest('button, a')) return;
    this.box.setPointerCapture(event.pointerId);
    this.fingers.set(event.pointerId, { x: event.clientX, y: event.clientY });
    this.spread = this.distance();
  }

  distance() {
    const [a, b] = [...this.fingers.values()];
    return b ? Math.hypot(a.x - b.x, a.y - b.y) : 0;
  }

  move(event) {
    const before = this.fingers.get(event.pointerId);
    if (!before || !this.center) return;
    this.fingers.set(event.pointerId, { x: event.clientX, y: event.clientY });
    if (this.fingers.size > 1) {
      const now = this.distance();
      if (now > this.spread * 1.5 || now < this.spread / 1.5) {
        this.zoomBy(now > this.spread ? 1 : -1);
        this.spread = now;
      }
      return;
    }
    const world = TILE * 2 ** this.zoom;
    this.following = false;
    this.center = { x: this.center.x - (event.clientX - before.x) / world, y: this.center.y - (event.clientY - before.y) / world };
    this.draw();
  }

  draw() {
    if (!this.center || !this.person) return;
    const world = TILE * 2 ** this.zoom;
    const { clientWidth: width, clientHeight: height } = this.box;
    const left = this.center.x * world - width / 2;
    const top = this.center.y * world - height / 2;
    const wanted = new Set();
    for (let x = Math.floor(left / TILE); x * TILE < left + width; x++) {
      for (let y = Math.max(0, Math.floor(top / TILE)); y * TILE < top + height && y < 2 ** this.zoom; y++) {
        const column = ((x % 2 ** this.zoom) + 2 ** this.zoom) % 2 ** this.zoom;
        const key = `${this.zoom}/${column}/${y}`;
        wanted.add(key);
        let image = this.shown.get(key);
        if (!image) {
          image = document.createElement('img');
          image.alt = '';
          image.draggable = false;
          image.src = `https://tile.openstreetmap.org/${key}.png`;
          this.shown.set(key, image);
          this.tiles.append(image);
        }
        image.style.left = Math.round(x * TILE - left) + 'px';
        image.style.top = Math.round(y * TILE - top) + 'px';
      }
    }
    for (const [key, image] of this.shown) if (!wanted.has(key)) { image.remove(); this.shown.delete(key); }
    const size = 2 * this.accuracy / this.metersPerWorld * world;
    for (const part of [this.marker, this.circle]) {
      part.hidden = part === this.circle && size < 22;
      part.style.left = this.person.x * world - left + 'px';
      part.style.top = this.person.y * world - top + 'px';
    }
    this.circle.style.width = this.circle.style.height = size + 'px';
  }
}
