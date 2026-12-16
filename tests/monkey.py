#!/usr/bin/env python3
# A player who can only touch what is on the screen. It taps visible buttons and cards at random (sometimes
# a long press, sometimes a blind tap) and reports: buttons hidden under panels, moments where nothing it can
# see moves the game on (a soft lock), and script errors. Usage: GAME_URL=http://localhost:8795/index.html monkey.py <phone|desk> <vi|en> <tutorial|match|online-menu> <seed> [actions]
import asyncio, json, random, sys
from playwright.async_api import async_playwright
dev, lang, mode, seed = sys.argv[1], sys.argv[2], sys.argv[3], int(sys.argv[4])
N = int(sys.argv[5]) if len(sys.argv) > 5 else 900
R = random.Random(seed)
BASE = __import__('os').environ.get('GAME_URL', 'http://localhost:8795/index.html')
SHOTS = __import__('os').environ.get('SHOTS', 'test-shots')
__import__('os').makedirs(SHOTS, exist_ok=True)
U = f'{BASE}?check=1&seed={seed}&lang={lang}'
VIS = """(()=>{ // buttons a player can see: not under a later information panel
  const out=[]; const bs=ui.buttons||[];
  bs.forEach((b,i)=>{ const cx=b.x+b.w/2, cy=b.y+b.h/2;
    const hid=(ui.covers||[]).some(c=>c.arr===bs && i<c.n && cx>c.x && cx<c.x+c.w && cy>c.y && cy<c.y+c.h);
    if(!hid && b.w>4 && b.h>4) out.push({id:b.id||'', x:cx, y:cy, view:!!b.view}); });
  const cards=(ui.cards||[]).filter(c=>!c.empty).map(c=>({id:'card', x:c.x+c.w/2, y:c.y+c.h/2}));
  return {b:out, c:cards};
})()"""
KEY = "JSON.stringify([scene, state&&state.G&&state.G.phase, state&&state.G&&state.G.turn, state&&state.tut&&state.tut.i, !!(state&&state.view), !!(state&&state.pick), !!(state&&state.exitAsk), settings.open, rules.open, state&&state.G&&state.G.p[0].hand.length, state&&state.slots&&state.slots.filter(Boolean).length, state&&state.G&&state.G.p.map(p=>p.hp).join('/')])"
async def main():
    async with async_playwright() as p:
        b = await p.chromium.launch()
        if dev == 'phone': ctx = await b.new_context(viewport={'width': 852, 'height': 393}, screen={'width': 852, 'height': 393}, device_scale_factor=1, is_mobile=True, has_touch=True)
        else: ctx = await b.new_context(viewport={'width': 1280, 'height': 720})
        pg = await ctx.new_page(); errs = []; pg.on('pageerror', lambda e: errs.append(str(e)[:200]))
        await pg.goto(U); await pg.wait_for_timeout(1500)
        r = await pg.evaluate("(()=>{const r=canvas.getBoundingClientRect(); return [r.left, r.top, r.width/W, r.height/H]})()")
        async def tap(x, y, long=False):
            X, Y = r[0] + x * r[2], r[1] + y * r[3]
            if dev == 'phone' and not long: await pg.touchscreen.tap(X, Y)
            else:
                await pg.mouse.move(X, Y); await pg.mouse.down()
                await pg.wait_for_timeout(650 if long else 40); await pg.mouse.up()
        # start from the title screen the way a player would
        if mode == 'tutorial': await pg.evaluate("startTutorial(); scene='play'")
        elif mode == 'match': await pg.evaluate("titleDiff = %d; reset(titleDiff); scene='play'" % R.randrange(4))
        else: await pg.evaluate("enterOnline()")
        last, same, stuck, ends, keys = None, 0, [], 0, set()
        for step in range(N):
            await pg.wait_for_timeout(R.choice([60, 120, 200, 400]))
            k = await pg.evaluate(KEY); keys.add(k)
            same = same + 1 if k == last else 0; last = k
            sc = json.loads(k)[0]
            if sc in ('over', 'results') or (mode != 'online-menu' and sc == 'title'):
                ends += 1
                if mode == 'tutorial' or ends >= 2: break
                await pg.evaluate("reset(1); scene='play'"); continue
            if same == 70:  # 70 actions and nothing on screen moved the game on
                stuck.append(k); await pg.screenshot(path=f'{SHOTS}/stuck-{dev}-{lang}-{mode}-{seed}-{len(stuck)}.png')
                if len(stuck) >= 2: break
            v = await pg.evaluate(VIS)
            bs = [x for x in v['b'] if x['id'] not in ('exit', 'tutSkip', 'back', 'cancel', 'menu', 'lang' + ('en' if lang == 'vi' else 'vi'), 'langvi', 'langen', 'itch', 'full')]
            roll = R.random()
            if roll < 0.06: await tap(R.uniform(0, 1280), R.uniform(0, 720))            # a blind tap
            elif roll < 0.12 and v['c']: c = R.choice(v['c']); await tap(c['x'], c['y'], long=True)  # a long press
            elif roll < 0.45 and v['c']: c = R.choice(v['c']); await tap(c['x'], c['y'])
            elif bs: t = R.choice(bs); await tap(t['x'], t['y'])
            else: await tap(R.uniform(0, 1280), R.uniform(0, 720))
        cov = await pg.evaluate("(()=>{ const u={}; for (const c of (window.__covered||[])) u[JSON.stringify(c)]=(u[JSON.stringify(c)]||0)+1; return u; })()")
        print(json.dumps({'run': f'{dev} {lang} {mode} {seed}', 'steps': step + 1, 'ended': ends, 'states': len(keys), 'stuck': stuck, 'covered': cov, 'errors': errs[:3]}, ensure_ascii=False))
        await b.close()
        return bool(stuck or cov or errs)
sys.exit(1 if asyncio.run(main()) else 0)
