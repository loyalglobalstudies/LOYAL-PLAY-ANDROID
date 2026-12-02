const { registerPlugin } = window.Capacitor;
const LoyalTts = registerPlugin("LoyalTts");

window.generateLoyalHindiAudio = async function (text, filename) {
  if (!text || !text.trim()) {
    alert("Hindi text likhiye.");
    return;
  }

  try {
    const result = await LoyalTts.synthesize({
      text: text.trim(),
      filename: filename || "LOYAL_HINDI_TEST.wav"
    });

    alert(
      "Hindi voice saved!\n" +
      result.folder + "/" + result.filename +
      "\nSize: " + result.bytes + " bytes"
    );
    return result;
  } catch (error) {
    alert("Voice generation failed: " + error.message);
    throw error;
  }
};
