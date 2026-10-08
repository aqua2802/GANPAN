/* Paste into the browser console on design/prototype/index.html.
   For every card: are the four corners of the measured word rectangle inside the highlight ellipse,
   inside the card (6 unit margin), is the whole ellipse on the card, and is the word inside the card-back crop (2:1)?
   This checks geometry only: the word rectangles themselves were measured by eye and must be
   confirmed by looking at each rendered card. */
(()=>{const rows=[];for(const c of CARDS){const p=PHOTOS[c.id],L=photoLayout(p);
  const ang=(p.ang||0)*Math.PI/180,cx=L.bx+L.bw/2,cy=L.by+L.bh/2,rx=L.bw/2*1.45+PAD,ry=L.bh/2*1.45+PAD;
  let maxE=0;for(const [x,y] of [[L.bx,L.by],[L.bx+L.bw,L.by],[L.bx,L.by+L.bh],[L.bx+L.bw,L.by+L.bh]]){const dx=x-cx,dy=y-cy;
    const u=dx*Math.cos(ang)+dy*Math.sin(ang),v=-dx*Math.sin(ang)+dy*Math.cos(ang);maxE=Math.max(maxE,(u/rx)**2+(v/ry)**2)}
  const m=6,inFrame=L.bx>=m&&L.by>=m&&L.bx+L.bw<=W-m&&L.by+L.bh<=H-m;
  const hw=Math.hypot(rx*Math.cos(ang),ry*Math.sin(ang)),hh=Math.hypot(rx*Math.sin(ang),ry*Math.cos(ang));
  const ellInCard=cx-hw>=0&&cx+hw<=W&&cy-hh>=0&&cy+hh<=H;
  const vb=cropSvg(c,2).match(/viewBox="([^"]+)"/)[1].split(' ').map(Number);
  const inBack=L.bx>=vb[0]&&L.bx+L.bw<=vb[0]+vb[2]&&L.by>=vb[1]&&L.by+L.bh<=vb[1]+vb[3];
  rows.push({id:c.id,word:c.ko,ellipse:maxE<=1,frame:inFrame,ellipseOnCard:ellInCard,back:inBack,zoomedOut:L.zoomed,ok:maxE<=1&&inFrame&&inBack&&ellInCard})}
  console.table(rows);return rows.filter(r=>!r.ok)})();
