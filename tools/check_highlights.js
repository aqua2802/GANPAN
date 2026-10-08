/* Paste into the browser console on design/prototype/index.html.
   For every card: are the four corners of the measured word rectangle inside the highlight ellipse,
   inside the card (6 unit margin), is the whole ellipse on the card, and is the word inside the card-back crop (2:1)?
   This checks geometry only: the word rectangles themselves were measured by eye and must be
   confirmed by looking at each rendered card. */
(()=>{const rows=[];for(const c of CARDS){const p=PHOTOS[c.id],L=photoLayout(p);
  const ang=(p.ang||0)*Math.PI/180,ca=Math.abs(Math.cos(ang)),sa=Math.abs(Math.sin(ang)),cx=L.bx+L.bw/2,cy=L.by+L.bh/2;
  const rx=L.bw/2*1.45+PAD,ry=L.bh/2*1.45+PAD;
  const ellipseOk=(L.bw/2/rx)**2+(L.bh/2/ry)**2<=1;                       // word rectangle (in its own frame) inside the ellipse
  const wx=L.bw/2*ca+L.bh/2*sa,wy=L.bw/2*sa+L.bh/2*ca,m=6;                // tilted word: half extents on the card
  const frame=cx-wx>=m&&cx+wx<=W-m&&cy-wy>=m&&cy+wy<=H-m;
  const hw=rx*ca+ry*sa,hh=rx*sa+ry*ca,ellInCard=cx-hw>=-.5&&cx+hw<=W+.5&&cy-hh>=-.5&&cy+hh<=H+.5;
  const vb=cropSvg(c,2).match(/viewBox="([^"]+)"/)[1].split(' ').map(Number);
  const inBack=cx-wx>=vb[0]&&cx+wx<=vb[0]+vb[2]&&cy-wy>=vb[1]&&cy+wy<=vb[1]+vb[3];
  rows.push({id:c.id,word:c.ko,ellipse:ellipseOk,wordOnCard:frame,ellipseOnCard:ellInCard,back:inBack,zoomedOut:L.zoomed,ok:ellipseOk&&frame&&ellInCard&&inBack})}
  console.table(rows);return rows.filter(r=>!r.ok)})();
