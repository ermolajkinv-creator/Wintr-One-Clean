(
set -e
if ! command -v adb >/dev/null; then
    echo 'Устанавливаю Android Platform-Tools для связи с этим телефоном.'
    pkg install -y android-tools
fi
echo 'Включи Wi-Fi и «Беспроводная отладка» в меню разработчика Android.'
echo 'В режиме разделённого экрана открой «Связать устройство с помощью кода».'
read -r -p 'Порт сопряжения из окна с кодом (Enter, если уже сопряжено) > ' pair
if [[ -n $pair ]]; then
    [[ $pair =~ ^[0-9]{1,5}$ ]] || { echo 'Нужны только цифры порта после двоеточия.'; exit 1; }
    echo 'Когда ADB попросит код, введи шесть цифр с телефона.'
    adb pair "127.0.0.1:$pair"
fi
read -r -p 'Порт со строки «IP-адрес и порт» на главном экране беспроводной отладки > ' port
[[ $port =~ ^[0-9]{1,5}$ ]] || { echo 'Нужны только цифры порта после двоеточия.'; exit 1; }
target="127.0.0.1:$port"
adb connect "$target"
adb -s "$target" get-state >/dev/null || { echo 'Проверь порт подключения. Он отличается от порта сопряжения.'; exit 1; }
adb -s "$target" shell -T sh <<'GALLERY_FILES'
base=/sdcard/Download/LocalMind
mkdir -p "$base" || exit 1
for pkg in com.google.ai.edge.gallery com.google.aiedge.gallery; do
    src="/sdcard/Android/data/$pkg/files"
    [ -d "$src" ] || continue
    find "$src" -type f \( -iname '*.litertlm' -o -iname '*.gguf' \) -print0
done | (
    n=0
    failed=0
    while IFS= read -r -d '' file; do
        [ -s "$file" ] || continue
        rel=${file#/sdcard/Android/data/}
        out="$base/$rel"
        folder=${out%/*}
        if [ -e "$out" ]; then
            if cmp "$file" "$out" >/dev/null 2>&1; then
                echo "Уже есть  ${file##*/}"
                n=$((n+1))
            else
                echo "Имя занято другой копией, файл пропущен  $out"
                failed=$((failed+1))
            fi
            continue
        fi
        mkdir -p "$folder" || { failed=$((failed+1)); continue; }
        tmp=$(mktemp "$folder/.copy-XXXXXX") || { failed=$((failed+1)); continue; }
        echo "Копирую  ${file##*/}"
        if cp "$file" "$tmp" && [ "$(stat -c %s "$file")" = "$(stat -c %s "$tmp")" ] && mv -n "$tmp" "$out" && [ ! -e "$tmp" ]; then
            n=$((n+1))
        else
            rm -f "$tmp"
            echo "Не удалось скопировать  ${file##*/}"
            failed=$((failed+1))
        fi
    done
    echo "Доступно в Download/LocalMind — $n. Ошибок — $failed."
    if [ "$n" = 0 ]; then
        echo 'Проверь доступ к папке Gallery и свободное место. Закрытое хранилище и .task не поддерживаются.'
        exit 1
    fi
    echo 'LocalMind → Каталог Gallery → В LocalMind → Найти или импортировать файл → Выбрать папку → Загрузки → LocalMind'
    echo 'После копирования можно отключить беспроводную отладку.'
    [ "$failed" = 0 ]
)
GALLERY_FILES
)
