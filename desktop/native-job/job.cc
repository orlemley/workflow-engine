#include <napi.h>
#include <windows.h>

static HANDLE jobHandle = NULL;

Napi::Value CreateJob(const Napi::CallbackInfo& info) {
    Napi::Env env = info.Env();

    if (jobHandle != NULL) {
        return env.Undefined();
    }

    jobHandle = CreateJobObjectW(NULL, NULL);

    if (jobHandle == NULL) {
        Napi::Error::New(env, "CreateJobObject failed")
            .ThrowAsJavaScriptException();

        return env.Undefined();
    }

    JOBOBJECT_EXTENDED_LIMIT_INFORMATION jobInfo = {};

    jobInfo.BasicLimitInformation.LimitFlags = JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE;

    if (!SetInformationJobObject(jobHandle, JobObjectExtendedLimitInformation, &jobInfo, sizeof(jobInfo))) {
        CloseHandle(jobHandle);
        jobHandle = NULL;

        Napi::Error::New(env, "SetInformationJobObject failed")
            .ThrowAsJavaScriptException();

        return env.Undefined();
    }

    return env.Undefined();
}

Napi::Value AddProcess(const Napi::CallbackInfo& info) {
    Napi::Env env = info.Env();

    if (jobHandle == NULL) {
        Napi::Error::New(env, "Job has not been created")
            .ThrowAsJavaScriptException();

        return env.Undefined();
    }

    if (info.Length() < 1 || !info[0].IsNumber()) {
        Napi::TypeError::New(env, "PID must be a number")
            .ThrowAsJavaScriptException();

        return env.Undefined();
    }

    DWORD pid = info[0].As<Napi::Number>().Uint32Value();

    HANDLE processHandle = OpenProcess(PROCESS_SET_QUOTA | PROCESS_TERMINATE | PROCESS_QUERY_INFORMATION, FALSE, pid);

    if (processHandle == NULL) {
        Napi::Error::New(env, "OpenProcess failed")
            .ThrowAsJavaScriptException();

        return env.Undefined();
    }

    BOOL result = AssignProcessToJobObject(jobHandle, processHandle);

    CloseHandle(processHandle);

    if (!result) {
        Napi::Error::New(env, "AssignProcessToJobObject failed")
            .ThrowAsJavaScriptException();
    }

    return env.Undefined();
}

Napi::Object Init(Napi::Env env, Napi::Object exports) {
    exports.Set("createJob", Napi::Function::New(env, CreateJob));

    exports.Set("addProcess", Napi::Function::New(env, AddProcess));

    return exports;
}

NODE_API_MODULE(NODE_GYP_MODULE_NAME, Init)