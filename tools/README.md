# tools

## gesture_control.py

Ekrana dokunmadan, webcam ile el hareketleriyle imleci hareket ettirip
yakınlaştırma/uzaklaştırma yapan "Iron Man tarzı" dokunmatik olmayan kontrol
aracı.

- **Tek el**: İşaret parmağı ucu imleci sürükler. Baş parmak ile işaret
  parmağını birbirine yaklaştırmak (pinch) tıklama/sürükleme yapar.
- **İki el**: İki elin işaret parmağı arasındaki mesafe takip edilir.
  Elleri birbirinden uzaklaştırmak yakınlaştırır (zoom in), yaklaştırmak
  uzaklaştırır (zoom out) - hologram tutup çekme hareketi gibi.

### Kurulum

```bash
pip install -r requirements.txt
```

### Kullanım

```bash
python tools/gesture_control.py
```

Seçenekler:

| Bayrak | Açıklama | Varsayılan |
| --- | --- | --- |
| `--camera` | Kamera cihaz indeksi | `0` |
| `--sensitivity` | İmleç yumuşatma katsayısı (0-1) | `0.4` |
| `--pinch-threshold` | Pinch/tıklama için piksel mesafesi | `40.0` |
| `--zoom-threshold` | Bir zoom adımını tetiklemek için gereken piksel değişimi | `25.0` |
| `--margin` | Kamera görüntüsünün kenarlarında ölü bölge oranı | `0.15` |
| `--no-preview` | Kamera önizleme penceresini açma | kapalı |

Fareyi ekranın herhangi bir köşesine götürmek PyAutoGUI'nin fail-safe
özelliğini tetikleyip programı anında durdurur.
