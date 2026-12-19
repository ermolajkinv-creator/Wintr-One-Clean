"""Pack the text tensors of google/gemma-4-E4B-it for the portable Rust CPU reader.
Run on a desktop with Python 3.10+ and numpy, with the original local checkpoint.
"""
import argparse,json,struct,os,pathlib,numpy as np
from pathlib import Path
PREFIX='model.language_model.'
def tensors():
    yield 'embed_tokens.weight',262144,2560
    yield 'embed_tokens_per_layer.weight',262144,10752
    yield 'per_layer_model_projection.weight',10752,2560
    yield 'per_layer_projection_norm.weight',1,256
    yield 'norm.weight',1,2560
    for i in range(42):
        a='layers.%d.'%i
        n=512 if i%6==5 else 256
        for key in ['input_layernorm','post_attention_layernorm','pre_feedforward_layernorm','post_feedforward_layernorm','post_per_layer_input_norm']:
            yield a+key+'.weight',1,2560
        yield a+'layer_scalar',1,1
        yield a+'self_attn.q_norm.weight',1,n
        yield a+'self_attn.q_proj.weight',8*n,2560
        yield a+'self_attn.o_proj.weight',2560,8*n
        if i<24:
            yield a+'self_attn.k_norm.weight',1,n
            yield a+'self_attn.k_proj.weight',2*n,2560
            yield a+'self_attn.v_proj.weight',2*n,2560
        for key in ['gate','up']:yield a+'mlp.'+key+'_proj.weight',10240,2560
        yield a+'mlp.down_proj.weight',2560,10240
        yield a+'per_layer_input_gate.weight',256,2560
        yield a+'per_layer_projection.weight',2560,256

def tokenizer(src,out):
    d=json.loads(src.read_text(encoding="utf-8"))['model']
    v=d['vocab']
    assert d['type']=='BPE' and len(v)==262144 and v['<bos>']==2 and v['<turn|>']==106
    out.write(b'FROST4R1')
    for i,(piece,x) in enumerate(sorted(v.items(),key=lambda z:z[1])):
        data=piece.encode()
        assert i==x and len(data)<=255
        out.write(bytes([len(data)])+data)
    out.write(struct.pack('<I',len(d['merges'])))
    for a,b in d['merges']:
        out.write(struct.pack('<III',v[a],v[b],v[a+b]))

def q4(t):
    x=t.reshape(-1,32)
    # f32 scale followed by 16 pairs of signed int4, block size 32.
    scale=np.maximum(np.max(np.abs(x),axis=1)/np.float32(7),np.float32(1e-30))
    q=(np.rint(x/scale[:,None]).clip(-7,7)+8).astype('u1')
    packed=np.empty((len(x),20),dtype='u1')
    packed[:,:4]=scale.astype('<f4').view('u1').reshape(-1,4)
    packed[:,4:]=q[:,::2]|(q[:,1::2]<<4)
    return packed.tobytes()

def convert(src,dest,verify):
    with open(src/'model.safetensors','rb') as f:
        n=int.from_bytes(f.read(8),'little')
        assert 0<n<8_000_000
        index=json.loads(f.read(n))
        expected=0
        for name,r,c in tensors():
            data=index[PREFIX+name]
            assert data['shape']==([r,c] if r>1 else [c]) and data['dtype']=='BF16',name
            off,end=data['data_offsets']
            assert end-off==r*c*2
            expected+=r*c//32*20 if r>1 else 4*c
        print('Tensor bytes',expected)
        if verify:return
        target=dest.with_suffix('.partial')
        if dest.exists() or target.exists():raise FileExistsError('Choose a new target path')
        with target.open('xb') as out:
            tokenizer(src/'tokenizer.json',out)
            start=out.tell()
            for name,r,c in tensors():
                f.seek(n+8+index[PREFIX+name]['data_offsets'][0])
                for i in range(0,r,128):
                    count=min(128,r-i)*c
                    raw=np.fromfile(f,dtype='<u2',count=count)
                    if len(raw)!=count:raise EOFError(name)
                    x=(raw.astype('<u4')<<16).view('<f4')
                    if not np.isfinite(x).all():raise ValueError(name)
                    out.write(q4(x) if r>1 else x.tobytes())
                print(name,out.tell(),flush=True)
            assert out.tell()==start+expected
        target.rename(dest)
if __name__=='__main__':
    a=argparse.ArgumentParser()
    a.add_argument('folder',type=Path);a.add_argument('output',type=Path);a.add_argument('--verify-index',action='store_true')
    args=a.parse_args();convert(args.folder,args.output,args.verify_index)
