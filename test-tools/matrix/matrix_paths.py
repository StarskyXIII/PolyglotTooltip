import json
import os
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
SLOTS = json.loads((HERE / 'slots.json').read_text(encoding='utf-8'))
INSTANCES = Path(os.getenv('PT_MATRIX_INSTANCES') or
                 Path(os.getenv('APPDATA') or Path.home() / 'AppData/Roaming') / 'PrismLauncher/instances')
PRODUCT = ROOT / 'legacy/1.12.2/build/libs/polyglottooltip-1.12.2-forge-2.2.1.jar'
