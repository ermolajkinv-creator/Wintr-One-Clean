if(!window.globalThis)window.globalThis=window;
if(!Array.prototype.flat)Array.prototype.flat=function(){return [].concat.apply([],this)};
if(!Object.fromEntries)Object.fromEntries=function(entries){const out={};for(const e of entries)out[e[0]]=e[1];return out};
