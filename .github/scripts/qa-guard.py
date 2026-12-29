#!/usr/bin/env python3
"""Immutable APK and exact-source failed-group retry for public Android QA."""
import argparse, hashlib, json, os, pathlib, re, shutil, subprocess
ROOT = pathlib.Path(__file__).resolve().parents[2]
CALENDAR = (ROOT / ".github/scripts/calendar-e2e.py").exists()
GROUPS = ("events", "provider-layout", "routes-basic", "routes-mixed", "languages") if CALENDAR else ("full-keypad-flow",)
WORKFLOW = ".github/workflows/tests.yml"
BUILD = "Build and package tested debug APK"
PLAN = "Plan native checks"
AGG = "All mandatory native checks passed"
SHA = re.compile("[0-9a-f]{40}")


def require(ok, message):
    if not ok:
        raise ValueError(message)


def sha256(path):
    h = hashlib.sha256()
    with path.open("rb") as stream:
        for data in iter(lambda: stream.read(1024*1024), b""):
            h.update(data)
    return h.hexdigest()


def package(commit, source, directory):
    require(SHA.fullmatch(commit) and source.is_file() and source.stat().st_size > 0, "Invalid APK/source")
    directory.mkdir(exist_ok=False, parents=True)
    shutil.copyfile(source, directory/"app.apk")
    (directory/"manifest.json").write_text(json.dumps({"source": commit, "sha256": sha256(directory/"app.apk")})+"\n")
    verify(commit, directory)


def verify(commit, directory):
    require(SHA.fullmatch(commit) and {p.name for p in directory.iterdir()} == {"app.apk","manifest.json"}, "Unexpected artifact")
    require(all(p.is_file() and not p.is_symlink() for p in directory.iterdir()), "Invalid artifact")
    manifest=json.loads((directory/"manifest.json").read_text())
    require(set(manifest)=={"source","sha256"} and manifest["source"]==commit and
            (directory/"app.apk").stat().st_size > 0 and manifest["sha256"]==sha256(directory/"app.apk"),
            "APK source/digest mismatch")


def retry(run, response, repo, sha):
    require(run.get("head_sha")==sha and run.get("path")==WORKFLOW and run.get("run_attempt")==1 and
            run.get("head_repository",{}).get("full_name","").lower()==repo.lower() and
            run.get("event")=="workflow_dispatch" and run.get("status")=="completed" and run.get("conclusion")=="failure",
            "Only exact same-source completed failed full workflow may be reused")
    jobs=response.get("jobs",[])
    named={j.get("name"):j.get("conclusion") for j in jobs}
    require(len(named)==len(jobs)==response.get("total_count"),"Incomplete prior job inventory")
    expected={"Android 11 / "+g for g in GROUPS}
    actual={n for n in named if isinstance(n,str) and n.startswith("Android 11 / ")}
    require(actual==expected and all(named[n] in ("success","failure") for n in expected),"Incomplete prior native results")
    require(named.get(BUILD)=="success" and named.get(PLAN)=="success" and named.get(AGG)=="failure","Prior host/build/full QA not proved")
    failed=[g for g in GROUPS if named["Android 11 / "+g]=="failure"]
    require(failed,"No failed groups")
    return failed


def command(*args):
    return subprocess.check_output(args,text=True).strip()


def plan():
    e=os.environ
    sha,repo,rid=e["GITHUB_SHA"],e["GITHUB_REPOSITORY"],e["GITHUB_RUN_ID"]
    require(SHA.fullmatch(sha) and command("git","rev-parse","HEAD")==sha and rid.isdecimal(),"Wrong exact checkout")
    groups=GROUPS
    prior=e.get("PRIOR","")
    if prior:
        require(prior.isdecimal() and prior!=rid,"Invalid prior run")
        run=json.loads(command("gh","api",f"repos/{repo}/actions/runs/{prior}"))
        jobs=json.loads(command("gh","api",f"repos/{repo}/actions/runs/{prior}/jobs?per_page=100"))
        require(str(run.get("id"))==prior,"Wrong prior run")
        groups=retry(run,jobs,repo,sha)
        dst=pathlib.Path(e["RUNNER_TEMP"])/"prior-apk"
        dst.mkdir()
        subprocess.run(("gh","run","download",prior,"--repo",repo,"--name","qa-apk","--dir",str(dst)),check=True)
        verify(sha,dst)
        rid=prior
    with pathlib.Path(e["GITHUB_OUTPUT"]).open("a") as output:
        output.write("matrix="+json.dumps({"include":[{"group": g} for g in groups]},separators=(",",":"))+"\n")
        output.write("apk_run="+rid+"\n")
    print("Native groups:",", ".join(groups))


if __name__=="__main__":
    p=argparse.ArgumentParser();sub=p.add_subparsers(dest="cmd",required=True)
    sub.add_parser("plan")
    pack=sub.add_parser("package");pack.add_argument("commit");pack.add_argument("source",type=pathlib.Path);pack.add_argument("directory",type=pathlib.Path)
    v=sub.add_parser("verify");v.add_argument("commit");v.add_argument("directory",type=pathlib.Path)
    a=p.parse_args()
    if a.cmd=="plan":plan()
    elif a.cmd=="package":package(a.commit,a.source,a.directory)
    else:verify(a.commit,a.directory)
