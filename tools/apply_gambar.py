import pathlib

def sub(path, old, new):
    p = pathlib.Path(path)
    s = p.read_text(encoding='utf-8')
    assert s.count(old) == 1, (path, old, s.count(old))
    p.write_text(s.replace(old, new), encoding='utf-8')

J = 'app/src/main/java/com/example/'
sub(J + 'ui/StudioDrawOps.kt', 'private fun fillArea(', 'internal fun fillArea(')
sub(J + 'ui/StudioDrawOps.kt', 'private fun insertFill(', 'internal fun insertFill(')

u = J + 'ui/StudioUiState.kt'
sub(u, 'enum class AppScreen {', 'enum class AppScreen {\n    GAMBAR,')

m = J + 'MainActivity.kt'
sub(m, '''                AppScreen.DASHBOARD -> {
                    DashboardScreen(''', '''                AppScreen.GAMBAR -> {
                    com.example.ui.components.GambarScreen(
                        onBack = viewModel::openDashboard,
                        onSendToStudio = { viewModel.addDrawingProp(it) },
                        onMessage = { viewModel.showMessage(it) },
                    )
                }

                AppScreen.DASHBOARD -> Column(modifier = Modifier.fillMaxSize()) {
                    DashboardScreen(
                        modifier = Modifier.weight(1f),''')
sub(m, '''                        onOpenGuide = { viewModel.setShowGuideSheet(true) },
                    )
                }

                AppScreen.STUDIO -> {''', '''                        onOpenGuide = { viewModel.setShowGuideSheet(true) },
                    )
                    Button(
                        onClick = { viewModel.openGambar() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text("Gambar")
                    }
                }

                AppScreen.STUDIO -> {''')
sub(m, 'import com.example.ui.commitStroke\n', 'import com.example.ui.commitStroke\nimport com.example.ui.openGambar\nimport com.example.ui.showMessage\nimport com.example.ui.addDrawingProp\nimport androidx.compose.foundation.layout.navigationBars\n')

sub('ROADMAP.md', '  - [ ] Pintu masuk sendiri di aplikasi\n  - [ ] Layar kanvas penuh dengan kuas, lapisan, isi, dan dorong\n  - [ ] Proyek gambar disimpan terpisah dari proyek animasi\n', '  - [x] Pintu masuk sendiri (tombol Gambar di halaman depan)\n  - [x] Layar kanvas dengan 5 kuas, penghapus, isi, undo/redo, simpan PNG, dan Kirim ke Studio\n  - [ ] Lapisan, dorong, rapikan, jiplak, tinta cepat, dan zoom kanvas\n  - [ ] Banyak proyek gambar (sekarang satu, tersimpan otomatis dan terpisah)\n')
p = pathlib.Path('PENGUJIAN.md')
p.write_text(p.read_text(encoding='utf-8').rstrip('\n') + "\n- [ ] Layar Gambar: buka dari halaman depan, gambar, keluar, buka lagi (gambar masih ada). Simpan PNG muncul di Galeri. Kirim ke Studio muncul di tab Properti.\n", encoding='utf-8')
pathlib.Path(__file__).unlink()
