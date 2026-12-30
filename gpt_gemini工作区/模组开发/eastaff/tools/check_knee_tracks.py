"""Offline QA: compare Ea flexion sign with the *installed* Epic Fight reference."""
import argparse, json, math, zipfile
from pathlib import Path
def inspect(epic):
    mod=Path(__file__).resolve().parents[1]
    root=mod/'src/main/resources/assets/eastaff/animmodels/animations'
    with zipfile.ZipFile(epic) as z:
        ref=json.loads(z.read('assets/epicfight/animmodels/animations/biped/living/sneak.json'))
    def knee(m):
        return math.degrees(math.atan2(m[9],m[5]))
    basis={j['name']:knee(j['transform'][0]) for j in ref['animation'] if j['name'].startswith('Leg_')}
    count=0
    for name in ['rift','chains','crown']:
        tracks=json.loads((root/(name+'.json')).read_text())['animation']
        for leg in ['Leg_R','Leg_L']:
            track=next(j for j in tracks if j['name']==leg)
            angles=[knee(m) for m in track['transform']]
            for a in angles:
                assert 0 < a / basis[leg] and abs(a)<85, (name,leg,a,basis[leg])
                count+=1
            print(f'{name} {leg} {min(angles):.2f}..{max(angles):.2f} deg; reference {basis[leg]:.2f}')
    print(f'{count} keyframes on native bending side')
if __name__=='__main__':
    ap=argparse.ArgumentParser();ap.add_argument('epic');inspect(ap.parse_args().epic)
