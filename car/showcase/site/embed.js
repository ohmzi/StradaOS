// Puts one feature of the demo on any page:
//   <script src="https://stradaos.ohmz.cloud/embed.js" async></script>
//   <stradaos-demo feature="limit" controls></stradaos-demo>
// feature: any id from demo.js. controls: also show its buttons and sliders.
(()=>{
const base=new URL('.',document.currentScript.src).href;
if(customElements.get('stradaos-demo'))return;
customElements.define('stradaos-demo',class extends HTMLElement{
 static observedAttributes=['feature','controls'];
 connectedCallback(){if(this.f)return;const f=this.f=document.createElement('iframe');f.loading='lazy';f.allow='fullscreen';f.title='StradaOS demo';
  f.style.cssText='display:block;width:100%;aspect-ratio:2.2;border:0;border-radius:16px;background:#08090c;color-scheme:dark';
  this.style.display='block';this.src();this.append(f);
  this.on=e=>{if(e.source===f.contentWindow&&e.data&&e.data.stradaos==='height'&&e.data.height>0){f.style.aspectRatio='auto';f.style.height=Math.ceil(e.data.height)+'px'}};addEventListener('message',this.on)}
 disconnectedCallback(){removeEventListener('message',this.on);if(this.f)this.f.remove();this.f=null}
 attributeChangedCallback(){if(this.f)this.src()}
 src(){this.f.src=`${base}?embed${this.hasAttribute('controls')?'&controls':''}#${encodeURIComponent(this.getAttribute('feature')||'power')}`}
});
})();
