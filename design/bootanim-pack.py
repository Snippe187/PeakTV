# Packt design/bootanim zu bootanimation.zip (Android verlangt unkomprimiert).
import os
import zipfile

here = os.path.dirname(os.path.abspath(__file__))
src = os.path.join(here, 'bootanim')
with zipfile.ZipFile(os.path.join(here, 'bootanimation.zip'), 'w', zipfile.ZIP_STORED) as z:
    z.writestr('desc.txt', '1024 576 24\np 1 0 part0\np 0 0 part1\n')
    for part in ('part0', 'part1'):
        for name in sorted(os.listdir(os.path.join(src, part))):
            z.write(os.path.join(src, part, name), part + '/' + name)
