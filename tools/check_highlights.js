/* Paste into the browser console on design/prototype/index.html.
   For every card: the highlight is the word's four-corner quadrilateral. Checks that the quad (grown by the mark padding and
   stroke) lies fully on the 3:4 card and inside the card-back crop (2:1), and that its corners are inside the photo.
   Geometry only: the quads themselves are placed by eye and must be confirmed by looking at each rendered card. */
(()=>{const rows=[];for(const c of CARDS){const p=PHOTOS[c.id],L=c.layout,gq=c.quadPts,m=MARK_WHITE/2+1;
  const onCard=gq.every(([x,y])=>x>=m&&x<=W-m&&y>=m&&y<=H-m);
  const inPhoto=quadOf(p).every(([x,y])=>x>=0&&x<=1&&y>=0&&y<=1);
  const vb=cropSvg(c,2).match(/viewBox="([^"]+)"/)[1].split(' ').map(Number);
  const inBack=gq.every(([x,y])=>x>=vb[0]&&x<=vb[0]+vb[2]&&y>=vb[1]&&y<=vb[1]+vb[3]);
  rows.push({id:c.id,word:c.ko,onCard,inPhoto,inBack,zoomedOut:L.zoomed,ok:onCard&&inPhoto&&inBack})}
  console.table(rows);return rows.filter(r=>!r.ok)})();
