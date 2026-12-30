use tinyasr::{Event, Files, Models, Session, Word};
use std::{slice, ptr};

struct Engine {
    // Drop the session before freeing the immutable model it borrows.
    session: Session<'static>,
    model: *mut Models,
    output: String,
}

fn append(out: &mut String, words: Vec<Word>) {
    for word in words {
        if !word.join && !out.is_empty() { out.push(' '); }
        out.push_str(&word.text);
    }
}

#[unsafe(no_mangle)]
pub unsafe extern "C" fn koe_open(a:*const u8, n:usize, v:*const u8, k:usize, lang:i32) -> *mut Engine {
    let files=Files{asr:unsafe{slice::from_raw_parts(a,n)},vad:unsafe{slice::from_raw_parts(v,k)}};
    let Ok(mut m)=Models::load(files) else {return ptr::null_mut()};
    m.set_threads(4);
    let model=Box::into_raw(Box::new(m));
    let code=match lang {1=>"en",2=>"it",3=>"pt",4=>"fr",5=>"de",_=>"es"};
    let Ok(session)=Session::new(unsafe{&*model},code,Default::default()) else {
        unsafe{drop(Box::from_raw(model))}; return ptr::null_mut()
    };
    Box::into_raw(Box::new(Engine{session,model,output:String::new()}))
}

#[unsafe(no_mangle)]
pub unsafe extern "C" fn koe_step(handle:*mut Engine, pcm:*const i16, n:usize, len:*mut usize) -> *const u8 {
    let e=unsafe{&mut *handle};
    let events=if n==0 {e.session.finish()} else {
        let samples:Vec<_>=unsafe{slice::from_raw_parts(pcm,n)}.iter().map(|&x|x as f32/32768.).collect();
        e.session.push(&samples)
    };
    let mut changed=false;
    let mut partial=String::new();
    for ev in events {
        match ev {
            Event::Commit(w)=>{append(&mut e.output,w);partial.clear();}
            Event::Partial{open,tail}=>{partial.clear();append(&mut partial,open);append(&mut partial,tail);}
            Event::Replace(w)=>{e.output.clear();append(&mut e.output,w);}
            _=>continue,
        }
        changed=true;
    }
    if !changed && n!=0 {return ptr::null()}
    let mut result=e.output.clone();
    if !partial.is_empty() {
        if !result.is_empty(){result.push(' ');}
        result.push_str(&partial);
    }
    unsafe{*len=result.len()};
    Box::into_raw(result.into_bytes().into_boxed_slice()) as *const u8
}

#[unsafe(no_mangle)]
pub unsafe extern "C" fn koe_free(p:*mut u8,n:usize){
    unsafe{drop(Box::from_raw(ptr::slice_from_raw_parts_mut(p,n)))}
}
#[unsafe(no_mangle)]
pub unsafe extern "C" fn koe_close(handle:*mut Engine){
    let e=unsafe{Box::from_raw(handle)};
    let m=e.model;
    drop(e);
    unsafe{drop(Box::from_raw(m))}
}
#[unsafe(no_mangle)]
pub unsafe extern "C" fn koe_detect(a:*const u8,n:usize,v:*const u8,k:usize,pcm:*const i16,count:usize,extra:bool)->i32 {
    let Ok(mut lid)=tinyasr::lid::Model::from_bytes(unsafe{slice::from_raw_parts(a,n)}) else{return -1};
    lid.set_threads(4);
    if lid.set_vad(unsafe{slice::from_raw_parts(v,k)}).is_err(){return -1}
    let audio:Vec<_>=unsafe{slice::from_raw_parts(pcm,count)}.iter().map(|&s|s as f32/32768.).collect();
    let codes=["es","en","it","pt","fr","de"];
    let allowed=&codes[..if extra{6}else{4}];
    lid.detect(&audio,allowed).and_then(|(code,_)|allowed.iter().position(|&s|s==code)).map_or(-1,|i|i as i32)
}
