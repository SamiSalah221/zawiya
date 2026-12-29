import json,re,sys
C={}
def load(b):
    if b not in C:
        a=json.load(open(f'ara-{b}.json'))['hadiths']; e={x['hadithnumber']:x for x in json.load(open(f'eng-{b}.json'))['hadiths']}
        C[b]=(a,e)
    return C[b]
def clean(s): return re.sub(r'\s+',' ',re.sub('[\u200e\u200f\u200b\ufeff]','',s)).strip()
def bare(s):
    s=clean(s); s=re.sub('[\u0610-\u061a\u064b-\u065f\u0670\u06d6-\u06ed\u0640]','',s)
    return re.sub('[أإآٱ]','ا',s).replace('ى','ي').replace('ة','ه').replace('ئ','ي').replace('ؤ','و')
def get(b,n):
    a,e=load(b)
    return [x for x in a if str(x.get('arabicnumber',x['hadithnumber'])).split('.')[0]==str(n)] if b=='muslim' else [x for x in a if x['hadithnumber']==n]
def show(b,n,full=True):
    for x in get(b,n):
        g=x.get('grades') or load(b)[1].get(x['hadithnumber'],{}).get('grades') or []
        print(f"\n[{b} {x.get('arabicnumber')} | hn {x['hadithnumber']} | book {x['reference']}]",'; '.join(f"{i['name']}: {i['grade']}" for i in g)); print(clean(x['text']) if full else clean(x['text'])[:200])
if __name__=='__main__':
    for a in sys.argv[1:]:
        b,n=a.split(':'); show(b,int(n))
