"""A Windows desktop of its own for the bench: the game's window opens there, never on the user's.

Windows sends the mouse and the keyboard to the desktop on screen alone, so nothing the user does
reaches the game, and the game never takes the focus, the mouse or a corner of the screen. The keys
the bench sends go through the agent, inside the game (from 26.3), and the screenshots are the
game's own: neither needs the window to be seen.
"""
from __future__ import annotations

import ctypes
import os
import subprocess
import sys
from ctypes import wintypes

NAME = "lh-shader-bench"


class StartupInfo(ctypes.Structure):
    _fields_ = [("cb", wintypes.DWORD), ("lpReserved", wintypes.LPWSTR), ("lpDesktop", wintypes.LPWSTR),
                ("lpTitle", wintypes.LPWSTR), ("dwX", wintypes.DWORD), ("dwY", wintypes.DWORD), ("dwXSize", wintypes.DWORD),
                ("dwYSize", wintypes.DWORD), ("dwXCountChars", wintypes.DWORD), ("dwYCountChars", wintypes.DWORD),
                ("dwFillAttribute", wintypes.DWORD), ("dwFlags", wintypes.DWORD), ("wShowWindow", wintypes.WORD),
                ("cbReserved2", wintypes.WORD), ("lpReserved2", ctypes.c_void_p), ("hStdInput", wintypes.HANDLE),
                ("hStdOutput", wintypes.HANDLE), ("hStdError", wintypes.HANDLE)]


class ProcessInformation(ctypes.Structure):
    _fields_ = [("hProcess", wintypes.HANDLE), ("hThread", wintypes.HANDLE), ("dwProcessId", wintypes.DWORD),
                ("dwThreadId", wintypes.DWORD)]


def current() -> str:
    """The name of the desktop this process runs on."""
    user32, kernel32 = ctypes.windll.user32, ctypes.windll.kernel32
    user32.GetThreadDesktop.restype = wintypes.HANDLE
    name = ctypes.create_unicode_buffer(256)
    desktop = wintypes.HANDLE(user32.GetThreadDesktop(kernel32.GetCurrentThreadId()))
    user32.GetUserObjectInformationW(desktop, 2, name, ctypes.sizeof(name), None)  # UOI_NAME
    return name.value


def inside() -> bool:
    return current() == NAME


def run_again(memory: int = 0) -> int:
    """Runs this same command on the bench's desktop, its output here; its exit code. Everything it
    starts, the game included, stays there. Ended with this process, however it ends. Past
    `memory` bytes in all, 0 for no limit, Windows refuses it more: never the user's programs."""
    user32 = ctypes.WinDLL("user32", use_last_error=True)
    kernel32 = ctypes.WinDLL("kernel32", use_last_error=True)
    user32.CreateDesktopW.restype = wintypes.HANDLE
    user32.CreateDesktopW.argtypes = [wintypes.LPCWSTR, wintypes.LPCWSTR, ctypes.c_void_p, wintypes.DWORD, wintypes.DWORD, ctypes.c_void_p]
    for call in ("CreateJobObjectW", "GetStdHandle", "GetCurrentProcess"):
        getattr(kernel32, call).restype = wintypes.HANDLE
    desktop = user32.CreateDesktopW(NAME, None, None, 0, 0x10000000, None)  # GENERIC_ALL
    if not desktop:
        raise ctypes.WinError(ctypes.get_last_error())
    # A job that ends with this process takes the game with it: nobody could close it by hand there.
    job = wintypes.HANDLE(kernel32.CreateJobObjectW(None, None))
    limits = (ctypes.c_byte * 144)()  # JOBOBJECT_EXTENDED_LIMIT_INFORMATION, 64 bits
    ctypes.c_uint32.from_buffer(limits, 16).value = 0x2000 | (0x200 if memory else 0)  # LimitFlags: KILL_ON_JOB_CLOSE, JOB_MEMORY
    ctypes.c_uint64.from_buffer(limits, 120).value = memory  # JobMemoryLimit
    if not kernel32.SetInformationJobObject(job, 9, limits, len(limits)):
        raise ctypes.WinError(ctypes.get_last_error())
    out = wintypes.HANDLE(kernel32.GetStdHandle(-11 & 0xFFFFFFFF))
    kernel32.SetHandleInformation(out, 1, 1)  # inherited
    start = StartupInfo(cb=ctypes.sizeof(StartupInfo), lpDesktop=NAME, dwFlags=0x100, hStdOutput=out, hStdError=out)
    made = ProcessInformation()
    line = ctypes.create_unicode_buffer(subprocess.list2cmdline([sys.executable, *sys.argv]))
    # Suspended until it is in the job; no console window.
    if not kernel32.CreateProcessW(None, line, None, None, True, 0x4 | 0x08000000, None, os.getcwd(),
                                   ctypes.byref(start), ctypes.byref(made)):
        raise ctypes.WinError(ctypes.get_last_error())
    process = wintypes.HANDLE(made.hProcess)
    if not kernel32.AssignProcessToJobObject(job, process):
        kernel32.TerminateProcess(process, 1)
        raise ctypes.WinError(ctypes.get_last_error())
    kernel32.ResumeThread(wintypes.HANDLE(made.hThread))
    while kernel32.WaitForSingleObject(process, 500) == 0x102:  # so that Ctrl+C is heard
        pass
    code = wintypes.DWORD()
    kernel32.GetExitCodeProcess(process, ctypes.byref(code))
    return code.value
