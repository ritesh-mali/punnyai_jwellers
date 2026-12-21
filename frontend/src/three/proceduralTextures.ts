import * as THREE from 'three';

/**
 * Generates a tileable engraved Indian floral/geometric bump texture for the Kada cuff.
 */
export function createEngravingBumpTexture(): THREE.CanvasTexture {
  const size = 512;
  const canvas = document.createElement('canvas');
  canvas.width = size;
  canvas.height = size;
  const ctx = canvas.getContext('2d');
  if (ctx) {
    ctx.fillStyle = '#808080';
    ctx.fillRect(0, 0, size, size);

    // Border beading lines
    ctx.strokeStyle = '#ffffff';
    ctx.lineWidth = 4;
    ctx.beginPath();
    ctx.moveTo(0, 46);
    ctx.lineTo(size, 46);
    ctx.moveTo(0, size - 46);
    ctx.lineTo(size, size - 46);
    ctx.stroke();

    // Recessed dark framing grooves
    ctx.strokeStyle = '#303030';
    ctx.lineWidth = 5;
    ctx.beginPath();
    ctx.moveTo(0, 62);
    ctx.lineTo(size, 62);
    ctx.moveTo(0, size - 62);
    ctx.lineTo(size, size - 62);
    ctx.stroke();

    // Repeating diamond-and-lotus filigree motif
    const step = 64;
    for (let x = 0; x < size + step; x += step) {
      // Top & bottom granulated beads
      ctx.fillStyle = '#f0f0f0';
      ctx.beginPath();
      ctx.arc(x, 28, 8, 0, Math.PI * 2);
      ctx.arc(x, size - 28, 8, 0, Math.PI * 2);
      ctx.fill();

      // Central chased diamond
      ctx.strokeStyle = '#1f1f1f';
      ctx.lineWidth = 4;
      ctx.beginPath();
      ctx.moveTo(x, size / 2 - 96);
      ctx.lineTo(x + 28, size / 2);
      ctx.lineTo(x, size / 2 + 96);
      ctx.lineTo(x - 28, size / 2);
      ctx.closePath();
      ctx.stroke();

      // Raised petal highlight inside diamond
      ctx.strokeStyle = '#e8e8e8';
      ctx.lineWidth = 3;
      ctx.beginPath();
      ctx.moveTo(x, size / 2 - 64);
      ctx.quadraticCurveTo(x + 18, size / 2, x, size / 2 + 64);
      ctx.quadraticCurveTo(x - 18, size / 2, x, size / 2 - 64);
      ctx.stroke();

      // Inner recessed dot
      ctx.fillStyle = '#252525';
      ctx.beginPath();
      ctx.arc(x, size / 2, 10, 0, Math.PI * 2);
      ctx.fill();
      ctx.fillStyle = '#ffffff';
      ctx.beginPath();
      ctx.arc(x, size / 2, 4, 0, Math.PI * 2);
      ctx.fill();
    }
  }
  const tex = new THREE.CanvasTexture(canvas);
  tex.wrapS = THREE.RepeatWrapping;
  tex.wrapT = THREE.RepeatWrapping;
  tex.repeat.set(3, 1);
  tex.needsUpdate = true;
  return tex;
}

export function createFineSilverMaterial(roughness = 0.16): THREE.MeshStandardMaterial {
  return new THREE.MeshStandardMaterial({
    color: new THREE.Color('#E3E6EC'),
    metalness: 1,
    roughness,
    envMapIntensity: 1.45,
  });
}

export function createAntiqueSilverMaterial(): THREE.MeshStandardMaterial {
  return new THREE.MeshStandardMaterial({
    color: new THREE.Color('#CFD4DC'),
    metalness: 1,
    roughness: 0.24,
    envMapIntensity: 1.25,
  });
}
