// Small JNI bridge around Mozilla's bergamot-translator (offline neural translation).
// Text goes in and out as UTF-8 byte arrays, so emoji and other characters survive intact.
#include <jni.h>

#include <memory>
#include <mutex>
#include <string>
#include <vector>

#include "translator/parser.h"
#include "translator/response.h"
#include "translator/response_options.h"
#include "translator/service.h"
#include "translator/translation_model.h"

using namespace marian::bergamot;

namespace {

std::mutex gMutex;  // the translation service is used from one thread at a time
std::unique_ptr<BlockingService> gService;

struct ModelHandle {
  std::shared_ptr<TranslationModel> model;
};

std::string toString(JNIEnv* env, jbyteArray bytes) {
  const jsize len = env->GetArrayLength(bytes);
  std::string out(static_cast<size_t>(len), '\0');
  if (len > 0) env->GetByteArrayRegion(bytes, 0, len, reinterpret_cast<jbyte*>(&out[0]));
  return out;
}

jbyteArray toBytes(JNIEnv* env, const std::string& s) {
  jbyteArray arr = env->NewByteArray(static_cast<jsize>(s.size()));
  if (!s.empty()) env->SetByteArrayRegion(arr, 0, static_cast<jsize>(s.size()), reinterpret_cast<const jbyte*>(s.data()));
  return arr;
}

void throwJava(JNIEnv* env, const std::string& message) {
  jclass cls = env->FindClass("java/lang/RuntimeException");
  if (cls != nullptr) env->ThrowNew(cls, message.c_str());
}

}  // namespace

extern "C" {

JNIEXPORT jlong JNICALL Java_com_codepotro_borno_feature_ime_translate_BergamotNative_nativeLoad(
    JNIEnv* env, jclass, jbyteArray config) {
  try {
    std::lock_guard<std::mutex> lock(gMutex);
    if (!gService) {
      BlockingService::Config cfg;
      gService = std::make_unique<BlockingService>(cfg);
    }
    auto options = parseOptionsFromString(toString(env, config), /*validate=*/false);
    auto model = std::make_shared<TranslationModel>(options);
    return reinterpret_cast<jlong>(new ModelHandle{model});
  } catch (const std::exception& e) {
    throwJava(env, std::string("Bergamot load failed: ") + e.what());
  } catch (...) {
    throwJava(env, "Bergamot load failed");
  }
  return 0;
}

JNIEXPORT jbyteArray JNICALL Java_com_codepotro_borno_feature_ime_translate_BergamotNative_nativeTranslate(
    JNIEnv* env, jclass, jlong handle, jbyteArray text) {
  try {
    std::lock_guard<std::mutex> lock(gMutex);
    auto* h = reinterpret_cast<ModelHandle*>(handle);
    if (h == nullptr || !gService) {
      throwJava(env, "Bergamot model is not loaded");
      return nullptr;
    }
    std::vector<std::string> sources;
    sources.push_back(toString(env, text));
    std::vector<ResponseOptions> responseOptions(1);
    auto responses = gService->translateMultiple(h->model, std::move(sources), responseOptions);
    if (responses.empty()) return toBytes(env, "");
    return toBytes(env, responses[0].target.text);
  } catch (const std::exception& e) {
    throwJava(env, std::string("Bergamot translate failed: ") + e.what());
  } catch (...) {
    throwJava(env, "Bergamot translate failed");
  }
  return nullptr;
}

JNIEXPORT void JNICALL Java_com_codepotro_borno_feature_ime_translate_BergamotNative_nativeFree(
    JNIEnv*, jclass, jlong handle) {
  std::lock_guard<std::mutex> lock(gMutex);
  delete reinterpret_cast<ModelHandle*>(handle);
}

}  // extern "C"
