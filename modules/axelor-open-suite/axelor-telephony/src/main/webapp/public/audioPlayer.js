const audio = document.getElementById("audioPlayer");
const audioSource = document.getElementById("audioSource");
const idText = document.getElementById("recording-id-text");

function getQueryParameters() {
    const params = {};
    const queryString = window.location.search.substring(1);
    if (queryString) {
        queryString.split("&").forEach(pair => {
            const [key, value] = pair.split("=");
            params[decodeURIComponent(key)] = value ? decodeURIComponent(value) : "";
        });
    }
    return params;
}

function playAudio() {
    audio.play();
}

function pauseAudio() {
    audio.pause();
}

function stopAudio() {
    audio.pause();
    audio.currentTime = 0;
}

document.addEventListener("DOMContentLoaded", () => {
    const params = getQueryParameters();
    const recordingId = params["recording"];
    console.log("Параметры URL:", params);
    if (recordingId) {
        audioSource.src = `/axelor-erp/ws/audio/play/${recordingId}`;
        audio.load();
        idText.textContent = `ID записи: ${recordingId}`;
        alert(`ID записи: ${recordingId}`);
    } else {
        alert("Запись не найдена! Возможно, аудиофайл отправился в другое измерение...");
    }
});