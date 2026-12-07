-- コース（course）
INSERT INTO course (course_id, department_id, course_name)
SELECT @fixture_base+1+n, @fixture_base+1+(n DIV 2),
       ELT(n+1,'システム','ネットワーク','映像','グラフィック') FROM fixture_n WHERE n<4;
