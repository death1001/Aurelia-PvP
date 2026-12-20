from pathlib import Path
import sys
import zipfile

# Keep icons, effect art and the atlas. The dynamic item model belongs to the JAR.
source,target=map(Path,sys.argv[1:])
if source.resolve()==target.resolve():
    raise ValueError('Use a separate output path')
with zipfile.ZipFile(source) as old,zipfile.ZipFile(target,'w') as new:
    for file in old.infolist():
        if not file.filename.startswith('assets/eastaff/models/item/'):
            new.writestr(file,old.read(file))
