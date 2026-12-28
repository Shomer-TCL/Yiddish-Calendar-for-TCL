import importlib.util,pathlib,tempfile,unittest
spec=importlib.util.spec_from_file_location("qa",pathlib.Path(__file__).with_name("qa-guard.py"))
qa=importlib.util.module_from_spec(spec);spec.loader.exec_module(qa)
SHA="a"*40
REPO="Shomer-TCL/fixture"


class GuardTest(unittest.TestCase):
    def test_artifact_source_and_digest(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=pathlib.Path(tmp);apk=root/"apk";apk.write_bytes(b"synthetic")
            qa.package(SHA,apk,root/"bundle")
            qa.verify(SHA,root/"bundle")
            with self.assertRaises(ValueError):qa.verify("b"*40,root/"bundle")
            (root/"bundle/app.apk").write_bytes(b"changed")
            with self.assertRaises(ValueError):qa.verify(SHA,root/"bundle")

    def test_only_failed_exact_groups(self):
        run={"head_sha":SHA,"path":qa.WORKFLOW,"run_attempt":1,"head_repository":{"full_name":REPO},
             "event":"workflow_dispatch","status":"completed","conclusion":"failure"}
        jobs=[{"name":qa.BUILD,"conclusion":"success"},{"name":qa.PLAN,"conclusion":"success"},{"name":qa.AGG,"conclusion":"failure"}]
        jobs += [{"name":"Android 11 / "+g,"conclusion":"failure" if i==0 else "success"} for i,g in enumerate(qa.GROUPS)]
        response={"jobs":jobs,"total_count":len(jobs)}
        self.assertEqual(qa.retry(run,response,REPO,SHA),[qa.GROUPS[0]])
        with self.assertRaises(ValueError):qa.retry(run,response,REPO,"b"*40)
        jobs[-1]["conclusion"]="skipped"
        with self.assertRaises(ValueError):qa.retry(run,response,REPO,SHA)


if __name__=="__main__":unittest.main()
